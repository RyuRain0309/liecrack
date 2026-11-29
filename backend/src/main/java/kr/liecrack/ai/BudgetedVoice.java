package kr.liecrack.ai;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 서버 전체에서 하루에 보낼 수 있는 AI 호출 수를 막는다(비용 상한). 날짜는 한국 시간 기준으로 넘어간다.
 * 다 쓰면 {@link #available()}이 false가 되어 자유 질문은 꺼지고 말투 입히기는 대본 대사로 남는다.
 */
public class BudgetedVoice implements NpcVoice {

    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private final NpcVoice delegate;
    private final int dailyLimit;
    private final Clock clock;
    private LocalDate day;
    private int used;

    public BudgetedVoice(NpcVoice delegate, int dailyLimit, Clock clock) {
        this.delegate = delegate;
        this.dailyLimit = dailyLimit;
        this.clock = clock;
    }

    @Override
    public boolean available() {
        return delegate.available() && remaining() > 0;
    }

    @Override
    public VoiceReply reply(VoiceRequest request) {
        if (!take()) {
            throw new VoiceException("오늘 쓸 수 있는 AI 호출을 다 썼다");
        }
        return delegate.reply(request);
    }

    public synchronized int remaining() {
        rollOver();
        return Math.max(0, dailyLimit - used);
    }

    private synchronized boolean take() {
        rollOver();
        if (used >= dailyLimit) {
            return false;
        }
        used++;
        return true;
    }

    private void rollOver() {
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
    }
}
