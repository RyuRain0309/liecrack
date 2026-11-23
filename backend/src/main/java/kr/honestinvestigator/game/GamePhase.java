package kr.honestinvestigator.game;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 게임 페이즈와 허용된 전이.
 * <pre>
 * CASE_INTRO → INVESTIGATE → REPORT → MEETING ─┬→ INVESTIGATE (다음 라운드)
 *                                              └→ FINAL_VOTE (마지막 라운드 후) → REVEAL
 * </pre>
 * MEETING: 리포트가 공개되고 이의 제기를 할 수 있는 단계(솔로에서는 토론 타이머 없음).
 * LOBBY/ROLE_ASSIGN은 3단계(멀티플레이)에서 추가한다.
 */
public enum GamePhase {
    CASE_INTRO,
    INVESTIGATE,
    REPORT,
    MEETING,
    FINAL_VOTE,
    REVEAL;

    private static final Map<GamePhase, Set<GamePhase>> NEXT = Map.of(
            CASE_INTRO, EnumSet.of(INVESTIGATE),
            INVESTIGATE, EnumSet.of(REPORT),
            REPORT, EnumSet.of(MEETING),
            MEETING, EnumSet.of(INVESTIGATE, FINAL_VOTE),
            FINAL_VOTE, EnumSet.of(REVEAL),
            REVEAL, EnumSet.noneOf(GamePhase.class));

    public boolean canTransitionTo(GamePhase next) {
        return NEXT.get(this).contains(next);
    }
}
