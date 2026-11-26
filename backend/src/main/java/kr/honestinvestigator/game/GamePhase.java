package kr.honestinvestigator.game;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 게임 단계와 허용된 전이.
 * <pre>
 * CASE_INTRO → INVESTIGATE ⇄ ACCUSE → CONFRONT → REVEAL
 *                  │  ↑ ↘        └──────────────→ REVEAL (엉뚱한 사람을 지목)
 *                  │  └─ CONFRONT (물러나기: 신뢰도 -1 / 다시 지목하면 대결로 바로)
 *                  └────────────────────────────→ REVEAL (신뢰도를 모두 잃음)
 * CONFRONT: 범인의 최후의 반론을 증거로 하나씩 깨는 대결. 범인은 바꿀 수 없고,
 *           신뢰도 1을 내고 물러나 더 조사한 뒤 같은 범인과 남은 반론부터 이어 갈 수 있다.
 * </pre>
 */
public enum GamePhase {
    CASE_INTRO,
    INVESTIGATE,
    ACCUSE,
    CONFRONT,
    REVEAL;

    private static final Map<GamePhase, Set<GamePhase>> NEXT = Map.of(
            CASE_INTRO, EnumSet.of(INVESTIGATE),
            INVESTIGATE, EnumSet.of(ACCUSE, CONFRONT, REVEAL),
            ACCUSE, EnumSet.of(INVESTIGATE, CONFRONT, REVEAL),
            CONFRONT, EnumSet.of(INVESTIGATE, REVEAL),
            REVEAL, EnumSet.noneOf(GamePhase.class));

    public boolean canTransitionTo(GamePhase next) {
        return NEXT.get(this).contains(next);
    }
}
