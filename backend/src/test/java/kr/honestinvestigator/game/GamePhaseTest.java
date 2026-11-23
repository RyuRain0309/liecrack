package kr.honestinvestigator.game;

import static kr.honestinvestigator.game.GamePhase.CASE_INTRO;
import static kr.honestinvestigator.game.GamePhase.FINAL_VOTE;
import static kr.honestinvestigator.game.GamePhase.INVESTIGATE;
import static kr.honestinvestigator.game.GamePhase.MEETING;
import static kr.honestinvestigator.game.GamePhase.REPORT;
import static kr.honestinvestigator.game.GamePhase.REVEAL;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GamePhaseTest {

    private static Set<GamePhase> nextOf(GamePhase from) {
        Set<GamePhase> next = EnumSet.noneOf(GamePhase.class);
        for (GamePhase to : GamePhase.values()) {
            if (from.canTransitionTo(to)) {
                next.add(to);
            }
        }
        return next;
    }

    @Test
    void 허용된_전이만_가능하다() {
        assertThat(nextOf(CASE_INTRO)).containsExactly(INVESTIGATE);
        assertThat(nextOf(INVESTIGATE)).containsExactly(REPORT);
        assertThat(nextOf(REPORT)).containsExactly(MEETING);
        assertThat(nextOf(MEETING)).containsExactlyInAnyOrder(INVESTIGATE, FINAL_VOTE);
        assertThat(nextOf(FINAL_VOTE)).containsExactly(REVEAL);
        assertThat(nextOf(REVEAL)).isEmpty();
    }
}
