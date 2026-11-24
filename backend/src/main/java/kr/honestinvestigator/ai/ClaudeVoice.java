package kr.honestinvestigator.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.honestinvestigator.ai.VoiceRequest.Turn;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Claude Messages API(Anthropic 또는 BAZE 게이트웨이의 Claude 호환 주소)로 인물을 연기한다.
 * 응답은 JSON {reveal, reply, mentioned}로 받고, 털어놓은 id는 요청의 후보 안에서만 인정한다.
 * 구조화 출력을 쓰지 못하는 경로를 대비해, 응답 앞뒤에 다른 글이나 코드 펜스가 붙어도 JSON 부분만 읽는다.
 * Spring 의존 없음(연결은 {@link AiConfig}).
 */
public final class ClaudeVoice implements NpcVoice, AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

    private final AnthropicClient client;
    private final String model;
    private final OutputConfig.Effort effort;
    private final boolean structuredOutput;
    private final boolean refusalFallback;

    /**
     * @param structuredOutput JSON 스키마로 응답 형식을 강제한다. 경로가 지원하지 않으면 끄고 프롬프트 지시만으로 받는다
     * @param refusalFallback  안전 분류기가 거절하면 서버가 다른 모델로 다시 시도하게 한다(beta, Opus/Sonnet 전용)
     */
    public ClaudeVoice(AnthropicClient client, String model, String effort, boolean structuredOutput,
                       boolean refusalFallback) {
        this.client = client;
        this.model = model;
        this.effort = OutputConfig.Effort.of(effort);
        this.structuredOutput = structuredOutput;
        this.refusalFallback = refusalFallback;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public VoiceReply reply(VoiceRequest request) {
        Set<String> allowed = new LinkedHashSet<>();
        request.revealable().forEach(f -> allowed.add(f.id()));

        MessageCreateParams.Builder b = MessageCreateParams.builder()
                .model(model)
                .maxTokens(4000L)
                .system(PromptBuilder.system(request))
                .outputConfig(outputConfig(allowed));
        for (Turn t : PromptBuilder.messages(request)) {
            if (t.detective()) {
                b.addUserMessage(t.text());
            } else {
                b.addAssistantMessage(t.text());
            }
        }
        if (refusalFallback) {
            b.putAdditionalHeader("anthropic-beta", FALLBACK_BETA);
            b.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
        }

        Message m;
        try {
            m = client.messages().create(b.build());
        } catch (AnthropicException e) {
            throw new VoiceException("Claude API 호출 실패: " + e.getMessage(), e);
        }
        if (m.stopReason().filter(StopReason.REFUSAL::equals).isPresent()) {
            throw new VoiceException("인물 연기 요청이 거절됐다");
        }
        String text = m.content().stream()
                .flatMap(block -> block.text().stream())
                .map(TextBlock::text)
                .collect(Collectors.joining());
        return parse(text, allowed);
    }

    private OutputConfig outputConfig(Set<String> allowed) {
        OutputConfig.Builder b = OutputConfig.builder().effort(effort);
        if (structuredOutput) {
            b.format(format(allowed));
        }
        return b.build();
    }

    /**
     * {"reveal": [허용 id], "reply": string, "mentioned": [허용 id]} 형식.
     * 털어놓을 것이 없으면 id 칸을 빼서 아예 못 고르게 한다.
     */
    static JsonOutputFormat format(Set<String> allowed) {
        // 순서가 중요하다: 말할 항목을 고르고(reveal) → 대사를 쓰고(reply) → 실제로 말한 항목을 다시 적는다(mentioned)
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        Map<String, Object> ids = Map.of("type", "array",
                "items", Map.of("type", "string", "enum", List.copyOf(allowed)));
        if (!allowed.isEmpty()) {
            properties.put("reveal", ids);
            required.add("reveal");
        }
        properties.put("reply", Map.of("type", "string"));
        required.add("reply");
        if (!allowed.isEmpty()) {
            properties.put("mentioned", ids);
            required.add("mentioned");
        }
        JsonOutputFormat.Schema schema = JsonOutputFormat.Schema.builder()
                .putAdditionalProperty("type", JsonValue.from("object"))
                .putAdditionalProperty("properties", JsonValue.from(properties))
                .putAdditionalProperty("required", JsonValue.from(required))
                .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                .build();
        return JsonOutputFormat.builder().schema(schema).build();
    }

    /** 응답 JSON을 읽는다. 앞뒤의 다른 글은 무시하고, 허용되지 않은 id는 버린다. */
    static VoiceReply parse(String text, Set<String> allowed) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new VoiceException("AI 응답에 JSON이 없다");
        }
        JsonNode root;
        try {
            root = JSON.readTree(text.substring(start, end + 1));
        } catch (JacksonException e) {
            throw new VoiceException("AI 응답이 JSON이 아니다", e);
        }
        String reply = root.path("reply").asString("").strip();
        if (reply.isEmpty()) {
            throw new VoiceException("AI 응답에 대사가 없다");
        }
        // 미리 고른 것과 대사에 실제로 들어간 것을 합친다(빠뜨리면 플레이어가 들은 말을 증거로 못 쓴다)
        Set<String> reveal = new LinkedHashSet<>();
        for (String field : List.of("reveal", "mentioned")) {
            for (JsonNode id : root.path(field)) {
                String s = id.asString("");
                if (allowed.contains(s)) {
                    reveal.add(s);
                }
            }
        }
        return new VoiceReply(reply, List.copyOf(reveal));
    }

    @Override
    public void close() {
        client.close();
    }
}
