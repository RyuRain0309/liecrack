package kr.liecrack.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import kr.liecrack.game.MutableClock;
import org.junit.jupiter.api.Test;

class BudgetedVoiceTest {

    private final AtomicInteger calls = new AtomicInteger();
    private final NpcVoice inner = new NpcVoice() {
        @Override
        public boolean available() {
            return true;
        }

        @Override
        public VoiceReply reply(VoiceRequest request) {
            calls.incrementAndGet();
            return new VoiceReply("네.", List.of());
        }
    };

    @Test
    void 하루_상한을_다_쓰면_꺼지고_한국_자정에_다시_켜진다() {
        // 한국 시간 2026-11-29 23:00
        MutableClock clock = new MutableClock(Instant.parse("2026-11-29T14:00:00Z"));
        BudgetedVoice voice = new BudgetedVoice(inner, 2, clock);

        voice.reply(null);
        voice.reply(null);
        assertThat(voice.available()).isFalse();
        assertThatThrownBy(() -> voice.reply(null)).isInstanceOf(VoiceException.class);
        assertThat(calls).hasValue(2);

        clock.advance(Duration.ofMinutes(59)); // 아직 23:59
        assertThat(voice.available()).isFalse();
        clock.advance(Duration.ofMinutes(1)); // 한국 자정
        assertThat(voice.available()).isTrue();
        assertThat(voice.remaining()).isEqualTo(2);
    }

    @Test
    void 연결이_없으면_상한과_상관없이_꺼져_있다() {
        BudgetedVoice voice = new BudgetedVoice(NpcVoice.DISABLED, 10, new MutableClock(Instant.EPOCH));
        assertThat(voice.available()).isFalse();
    }
}
