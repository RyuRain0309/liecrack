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
 * Claude API로 인물을 연기한다. 응답은 구조화 출력(JSON)으로 받고, 털어놓은 id는 요청의 후보 안에서만 인정한다.
 * Spring 의존 없음(연결은 {@link AiConfig}).
 */
public final class ClaudeVoice implements NpcVoice, AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

    private final AnthropicClient client;
    private final String model;
    private final OutputConfig.Effort effort;
    private final boolean refusalFallback;

    /**
     * @param refusalFallback 안전 분류기가 요청을 거절하면 서버가 다른 모델로 다시 시도하게 한다(beta)
     */
    public ClaudeVoice(AnthropicClient client, String model, String effort, boolean refusalFallback) {
        this.client = client;
        this.model = model;
        this.effort = OutputConfig.Effort.of(effort);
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
                .outputConfig(OutputConfig.builder().effort(effort).format(format(allowed)).build());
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

    /** {"reply": string, "reveal": [허용 id]} 형식. 털어놓을 것이 없으면 reveal을 빼서 아예 못 고르게 한다. */
    static JsonOutputFormat format(Set<String> allowed) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("reply", Map.of("type", "string"));
        List<String> required = new ArrayList<>(List.of("reply"));
        if (!allowed.isEmpty()) {
            properties.put("reveal", Map.of("type", "array",
                    "items", Map.of("type", "string", "enum", List.copyOf(allowed))));
            required.add("reveal");
        }
        JsonOutputFormat.Schema schema = JsonOutputFormat.Schema.builder()
                .putAdditionalProperty("type", JsonValue.from("object"))
                .putAdditionalProperty("properties", JsonValue.from(properties))
                .putAdditionalProperty("required", JsonValue.from(required))
                .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                .build();
        return JsonOutputFormat.builder().schema(schema).build();
    }

    /** 응답 JSON을 읽는다. 허용되지 않은 id는 버린다. */
    static VoiceReply parse(String json, Set<String> allowed) {
        JsonNode root;
        try {
            root = JSON.readTree(json);
        } catch (JacksonException e) {
            throw new VoiceException("AI 응답이 JSON이 아니다", e);
        }
        String reply = root.path("reply").asString("").strip();
        if (reply.isEmpty()) {
            throw new VoiceException("AI 응답에 대사가 없다");
        }
        Set<String> reveal = new LinkedHashSet<>();
        for (JsonNode id : root.path("reveal")) {
            String s = id.asString("");
            if (allowed.contains(s)) {
                reveal.add(s);
            }
        }
        return new VoiceReply(reply, List.copyOf(reveal));
    }

    @Override
    public void close() {
        client.close();
    }
}
