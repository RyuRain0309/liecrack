package kr.liecrack.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import kr.liecrack.game.MutableClock;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class RateLimiterTest {

    @Test
    void IP마다_1분에_정한_수까지만_받는다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-29T00:00:00Z"));
        RateLimiter limiter = new RateLimiter(5, Duration.ofMinutes(1), clock);
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire("1.1.1.1")).isTrue();
            clock.advance(Duration.ofSeconds(10));
        }
        assertThat(limiter.tryAcquire("1.1.1.1")).isFalse();
        assertThat(limiter.tryAcquire("2.2.2.2")).as("다른 IP는 따로 센다").isTrue();
        clock.advance(Duration.ofSeconds(10)); // 첫 요청이 1분 창 밖으로 나갔다
        assertThat(limiter.tryAcquire("1.1.1.1")).isTrue();
        assertThat(limiter.tryAcquire("1.1.1.1")).isFalse();
    }

    @Test
    void 클라이언트_IP는_X_Forwarded_For_맨_끝_값() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.9");
        assertThat(ClientIp.of(req)).isEqualTo("10.0.0.9");
        req.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.7");
        assertThat(ClientIp.of(req)).as("앞쪽은 접속한 쪽이 꾸밀 수 있다").isEqualTo("203.0.113.7");
    }
}
