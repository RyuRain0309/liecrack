package kr.honestinvestigator.game;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 게임 페이즈와 허용된 전이.
 * <pre>
 * CASE_INTRO → INVESTIGATE → REPORT ─┬→ INVESTIGATE (다음 라운드)
 *                                     └→ FINAL_VOTE (마지막 라운드 후) → REVEAL
 * </pre>
 * 2단계(1인 핫시트)에는 LOBBY/ROLE_ASSIGN/MEETING이 없다. 3~4단계에서 추가한다.
 */
public enum GamePhase {
    CASE_INTRO,
    INVESTIGATE,
    REPORT,
    FINAL_VOTE,
    REVEAL;

    private static final Map<GamePhase, Set<GamePhase>> NEXT = Map.of(
            CASE_INTRO, EnumSet.of(INVESTIGATE),
            INVESTIGATE, EnumSet.of(REPORT),
            REPORT, EnumSet.of(INVESTIGATE, FINAL_VOTE),
            FINAL_VOTE, EnumSet.of(REVEAL),
            REVEAL, EnumSet.noneOf(GamePhase.class));

    public boolean canTransitionTo(GamePhase next) {
        return NEXT.get(this).contains(next);
    }
}
