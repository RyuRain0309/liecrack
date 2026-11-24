package kr.honestinvestigator.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 키 설정으로 연결할 곳을 고르는 규칙. 실제 연결은 하지 않는다. */
class AiConfigTest {

    private static final String BAZE_URL = "https://factchat-cloud.mindlogic.ai/v1/gateway/claude";

    @Test
    void BAZE_키가_있으면_BAZE_게이트웨이로_보낸다() {
        var e = AiConfig.resolve(" baze-key ", BAZE_URL, "anthropic-key").orElseThrow();
        assertThat(e.name()).isEqualTo("BAZE API Gateway");
        assertThat(e.baseUrl()).isEqualTo(BAZE_URL);
        assertThat(e.apiKey()).isEqualTo("baze-key");
    }

    @Test
    void Anthropic_키만_있으면_기본_주소로_보낸다() {
        var e = AiConfig.resolve("", BAZE_URL, "anthropic-key").orElseThrow();
        assertThat(e.name()).isEqualTo("Anthropic API");
        assertThat(e.baseUrl()).isNull();
    }

    @Test
    void 키가_없으면_자유_질문을_끈다() {
        assertThat(AiConfig.resolve("", BAZE_URL, " ")).isEmpty();
        assertThat(AiConfig.resolve(null, BAZE_URL, null)).isEmpty();
    }
}
