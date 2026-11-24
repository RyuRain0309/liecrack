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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import kr.honestinvestigator.ai.VoiceRequest.Turn;

/**
 * Claude Messages API(Anthropic 또는 BAZE 게이트웨이의 Claude 호환 주소)로 인물을 연기한다.
 * 응답은 JSON {reveal, reply, mentioned}로 받고, 털어놓은 id는 요청의 후보 안에서만 인정한다.
 * 구조화 출력을 쓰지 못하는 경로를 대비해, 응답 앞뒤에 다른 글이나 코드 펜스가 붙어도 JSON 부분만 읽는다.
 * Spring 의존 없음(연결은 {@link AiConfig}).
 */
public final class ClaudeVoice implements NpcVoice, AutoCloseable {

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
        Set<String> allowed = ReplyFormat.allowed(request);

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

    static JsonOutputFormat format(Set<String> allowed) {
        JsonOutputFormat.Schema.Builder schema = JsonOutputFormat.Schema.builder();
        ReplyFormat.schema(allowed).forEach((k, v) -> schema.putAdditionalProperty(k, JsonValue.from(v)));
        return JsonOutputFormat.builder().schema(schema.build()).build();
    }

    static VoiceReply parse(String text, Set<String> allowed) {
        return ReplyFormat.parse(text, allowed);
    }

    @Override
    public void close() {
        client.close();
    }
}
