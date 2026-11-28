package kr.honestinvestigator.game;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 게임 단계와 허용된 전이.
 * <pre>
 * CASE_INTRO → INVESTIGATE ⇄ ACCUSE → CONFRONT → REVEAL
 *                  │  ↑                  │
 *                  │  └──────────────────┘ 물러나기(신뢰도 -1). 다시 지목하면 누구를 지목할지 처음부터 고른다
 *                  └────────────────────────────→ REVEAL (신뢰도를 모두 잃음)
 *                  ↑                                  │
 *                  └──────────────────────────────────┘ 실패했으면 재도전(조사로 돌아가 다시, 진상을 보면 끝)
 * CONFRONT: 지목당한 용의자의 최후의 반론을 증거로 하나씩 깨는 대결. 누구를 지목해도 시작되고,
 *           범인이 아니면 어떤 증거로도 깨지지 않는다. 그 대결에서 신뢰도를 다 잃으면 엉뚱한 사람을 지목한 것으로 끝난다.
 *           범인을 다시 지목하면 깬 반론 다음부터 이어 간다.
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
            INVESTIGATE, EnumSet.of(ACCUSE, REVEAL),
            ACCUSE, EnumSet.of(INVESTIGATE, CONFRONT),
            CONFRONT, EnumSet.of(INVESTIGATE, REVEAL),
            REVEAL, EnumSet.of(INVESTIGATE));

    public boolean canTransitionTo(GamePhase next) {
        return NEXT.get(this).contains(next);
    }
}
