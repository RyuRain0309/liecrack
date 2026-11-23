package kr.honestinvestigator.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 애플리케이션 컨텍스트가 샘플 시나리오를 검증하며 정상 기동하는지 확인한다. */
@SpringBootTest
class HealthControllerTest {

    @Autowired
    HealthController controller;

    @Test
    void 기동_후_시나리오_개수를_보고한다() {
        assertThat(controller.health()).isEqualTo(new HealthController.HealthResponse("UP", 1, 2));
    }
}
