package kr.liecrack.ai;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 자유 질문용 AI 연결. 어디로 보낼지는 game.ai.endpoint와 키로 정한다.
 * <ul>
 *   <li>{@code auto}(개발 기본): BAZE 키(BAZE_API_KEY)가 있으면 BAZE API Gateway의 Claude 호환 주소로,
 *       없고 Anthropic 키(ANTHROPIC_API_KEY)가 있으면 Anthropic API로 직접</li>
 *   <li>{@code anthropic}(배포, prod 프로필): BAZE 키는 보지 않고 Anthropic 키로 Anthropic API에만</li>
 *   <li>쓸 키가 없으면 자유 질문을 끈다</li>
 * </ul>
 * 키는 서버에만 두고 로그나 응답에 내보내지 않는다.
 */
@Configuration
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    /** @param baseUrl null이면 SDK 기본 주소(Anthropic) */
    record Endpoint(String name, String baseUrl, String apiKey) {
    }

    /** 연결 방식과 키 설정으로 연결할 곳을 고른다. auto면 BAZE가 우선, anthropic이면 Anthropic 키만 본다. */
    static Optional<Endpoint> resolve(String mode, String bazeKey, String bazeBaseUrl, String anthropicKey) {
        boolean anthropicOnly = "anthropic".equalsIgnoreCase(mode == null ? "" : mode.strip());
        if (!anthropicOnly && bazeKey != null && !bazeKey.isBlank()) {
            return Optional.of(new Endpoint("BAZE API Gateway", bazeBaseUrl, bazeKey.strip()));
        }
        if (anthropicKey != null && !anthropicKey.isBlank()) {
            return Optional.of(new Endpoint("Anthropic API", null, anthropicKey.strip()));
        }
        return Optional.empty();
    }

    /** 연결할 곳이 있으면 서버 전체 하루 호출 상한({@link BudgetedVoice})을 씌운다. */
    @Bean
    NpcVoice npcVoice(
            @Value("${game.ai.daily-limit}") int dailyLimit,
            @Value("${game.ai.endpoint:auto}") String endpointMode,
            @Value("${game.ai.provider:anthropic}") String provider,
            @Value("${game.ai.baze-openai-base-url}") String bazeOpenAiBaseUrl,
            @Value("${game.ai.baze-api-key:}") String bazeKey,
            @Value("${game.ai.baze-base-url}") String bazeBaseUrl,
            @Value("${game.ai.api-key:}") String anthropicKey,
            @Value("${game.ai.model}") String model,
            @Value("${game.ai.effort}") String effort,
            @Value("${game.ai.structured-output}") boolean structuredOutput,
            @Value("${game.ai.refusal-fallback}") boolean refusalFallback,
            @Value("${game.ai.timeout-seconds}") int timeoutSeconds) {
        NpcVoice voice = connect(endpointMode, provider, bazeOpenAiBaseUrl, bazeKey, bazeBaseUrl, anthropicKey,
                model, effort, structuredOutput, refusalFallback, timeoutSeconds);
        if (!voice.available()) {
            return voice;
        }
        log.info("AI 호출은 서버 전체에서 하루 {}회까지(한국 시간 자정에 초기화)", dailyLimit);
        return new BudgetedVoice(voice, dailyLimit, Clock.systemUTC());
    }

    private static NpcVoice connect(String endpointMode, String provider, String bazeOpenAiBaseUrl, String bazeKey,
                                    String bazeBaseUrl, String anthropicKey, String model, String effort,
                                    boolean structuredOutput, boolean refusalFallback, int timeoutSeconds) {
        Optional<Endpoint> endpoint = resolve(endpointMode, bazeKey, bazeBaseUrl, anthropicKey);
        if (endpoint.isEmpty() && "anthropic".equalsIgnoreCase(endpointMode.strip())) {
            log.warn("game.ai.endpoint=anthropic인데 ANTHROPIC_API_KEY가 없어 자유 질문을 끕니다.");
            return NpcVoice.DISABLED;
        }
        if (endpoint.isEmpty()) {
            log.info("AI 키(BAZE_API_KEY 또는 ANTHROPIC_API_KEY)가 없어 자유 질문을 끕니다"
                    + "(주제 질문, 감정, 모순 지적은 그대로 동작).");
            return NpcVoice.DISABLED;
        }
        Endpoint e = endpoint.get();
        if ("openai".equalsIgnoreCase(provider)) {
            if (e.baseUrl() == null) {
                log.warn("game.ai.provider=openai는 BAZE 키가 있어야 한다(OpenAI 호환 주소). 자유 질문을 끕니다.");
                return NpcVoice.DISABLED;
            }
            log.info("자유 질문 AI 연결: {} OpenAI 호환 주소({}, Spring AI), 모델 {}", e.name(), bazeOpenAiBaseUrl, model);
            return new SpringAiVoice(bazeOpenAiBaseUrl, e.apiKey(), model, structuredOutput);
        }
        AnthropicOkHttpClient.Builder client = AnthropicOkHttpClient.builder()
                .apiKey(e.apiKey())
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(1);
        if (e.baseUrl() != null) {
            client.baseUrl(e.baseUrl());
        }
        log.info("자유 질문 AI 연결: {} ({}), 모델 {}, effort {}", e.name(),
                e.baseUrl() == null ? "api.anthropic.com" : e.baseUrl(), model, effort);
        return new ClaudeVoice(client.build(), model, effort, structuredOutput, refusalFallback);
    }
}
