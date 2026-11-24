package kr.honestinvestigator.game;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 게임 단계와 허용된 전이.
 * <pre>
 * CASE_INTRO → INVESTIGATE ⇄ ACCUSE → REVEAL
 *                  └────────────────→ REVEAL (신뢰도를 모두 잃음)
 * </pre>
 */
public enum GamePhase {
    CASE_INTRO,
    INVESTIGATE,
    ACCUSE,
    REVEAL;

    private static final Map<GamePhase, Set<GamePhase>> NEXT = Map.of(
            CASE_INTRO, EnumSet.of(INVESTIGATE),
            INVESTIGATE, EnumSet.of(ACCUSE, REVEAL),
            ACCUSE, EnumSet.of(INVESTIGATE, REVEAL),
            REVEAL, EnumSet.noneOf(GamePhase.class));

    public boolean canTransitionTo(GamePhase next) {
        return NEXT.get(this).contains(next);
    }
}
