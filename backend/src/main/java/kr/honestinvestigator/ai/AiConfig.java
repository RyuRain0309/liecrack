package kr.honestinvestigator.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 자유 질문용 AI 연결. API 키(환경 변수 ANTHROPIC_API_KEY → game.ai.api-key)가 없으면 자유 질문을 끈다.
 * 키는 서버에만 두고 로그나 응답에 내보내지 않는다.
 */
@Configuration
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Bean
    NpcVoice npcVoice(
            @Value("${game.ai.api-key:}") String apiKey,
            @Value("${game.ai.model}") String model,
            @Value("${game.ai.effort}") String effort,
            @Value("${game.ai.refusal-fallback}") boolean refusalFallback,
            @Value("${game.ai.timeout-seconds}") int timeoutSeconds) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("ANTHROPIC_API_KEY가 없어 자유 질문을 끕니다(주제 질문, 감정, 모순 지적은 그대로 동작).");
            return NpcVoice.DISABLED;
        }
        AnthropicClient client = AnthropicOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(1)
                .build();
        log.info("자유 질문 AI 연결: 모델 {}, effort {}", model, effort);
        return new ClaudeVoice(client, model, effort, refusalFallback);
    }
}
