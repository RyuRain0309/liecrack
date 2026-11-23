package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.Suspect;
import kr.honestinvestigator.scenario.model.TimelineEvent;
import tools.jackson.databind.json.JsonMapper;

/**
 * 화면 JSON에 보여서는 안 되는 정보가 섞이지 않았는지 검사한다.
 * <ul>
 *   <li>REVEAL 전: 사건의 진실(범인 필드, 타임라인, 용의자 비밀)이 없어야 한다.</li>
 *   <li>차례인 직업이 모르는 단서(직접 찾지도, 공개되지도 않은 것)의 본문이 없어야 한다.</li>
 * </ul>
 */
public final class LeakCheck {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final GameViewMapper MAPPER = new GameViewMapper();

    private LeakCheck() {
    }

    public static String json(GameView view) {
        return JSON.writeValueAsString(view);
    }

    /** 지금 게임 상태로 화면을 만들어 검사하고 그 화면을 돌려준다. */
    public static GameView assertNoLeak(Game game) {
        GameView view = MAPPER.toView(game);
        String json = json(view);
        CaseFile c = game.caseFile();
        boolean revealed = game.phase() == GamePhase.REVEAL;

        if (!revealed) {
            assertThat(view.reveal()).isNull();
            assertThat(json).doesNotContain("culpritNpcId", "secrets", "solutionPath", "truth");
            for (TimelineEvent e : c.truth().timeline()) {
                assertThat(json).as("타임라인 유출").doesNotContain(e.event());
            }
            for (Suspect s : c.suspects()) {
                for (String secret : s.secrets()) {
                    assertThat(json).as("용의자 비밀 유출").doesNotContain(secret);
                }
            }
        }

        String viewer = game.activeJobId();
        for (Clue clue : c.clues()) {
            boolean allowed = game.publicClueIds().contains(clue.clueId())
                    || (viewer != null && game.foundBy(viewer).containsKey(clue.clueId()))
                    || (revealed && c.solutionPath().contains(clue.clueId()));
            if (!allowed) {
                assertThat(json).as("%s 단계에서 %s가 모르는 단서 %s 유출", game.phase(), viewer, clue.clueId())
                        .doesNotContain(clue.text());
            }
        }
        return view;
    }
}
