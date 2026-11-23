package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import kr.honestinvestigator.game.ChallengeState;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.SharedEntry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.Suspect;
import kr.honestinvestigator.scenario.model.TimelineEvent;
import tools.jackson.databind.json.JsonMapper;

/**
 * 화면 JSON에 보여서는 안 되는 정보가 섞이지 않았는지 검사한다.
 * <ul>
 *   <li>REVEAL 전: 사건의 진실(범인 필드, 타임라인, 용의자 비밀), 내부자 정체, 거짓 여부 표시가 없어야 한다.</li>
 *   <li>단서의 진짜 내용: 플레이어가 직접 찾았거나, 진짜로 공유됐거나, 거짓이 밝혀진 것만.</li>
 *   <li>단서의 거짓 버전: 내부자가 실제로 그 단서를 거짓으로 공유한 경우에만.</li>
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
            assertThat(json).doesNotContain("culpritNpcId", "secrets", "solutionPath", "truth", "insiderJobId",
                    "falseVersion", "falseText");
            for (TimelineEvent e : c.truth().timeline()) {
                assertThat(json).as("타임라인 유출").doesNotContain(e.event());
            }
            for (Suspect s : c.suspects()) {
                for (String secret : s.secrets()) {
                    assertThat(json).as("용의자 비밀 유출").doesNotContain(secret);
                }
            }
        }

        String player = game.playerJobId();
        Set<String> sharedLies = new HashSet<>();
        Set<String> knownTruth = new HashSet<>(game.foundBy(player).keySet());
        for (SharedEntry e : game.sharedEntries()) {
            if (e.revealsTruth()) {
                knownTruth.add(e.clueId());
            }
            if (e.falseVersion()) {
                sharedLies.add(e.clueId());
            }
            if (e.state() == ChallengeState.EXPOSED) {
                knownTruth.add(e.clueId());
            }
        }
        for (Clue clue : c.clues()) {
            boolean truthAllowed = knownTruth.contains(clue.clueId())
                    || (revealed && (c.solutionPath().contains(clue.clueId()) || sharedLies.contains(clue.clueId())));
            if (!truthAllowed) {
                assertThat(json).as("%s 단계에서 모르는 단서 %s의 진짜 내용 유출", game.phase(), clue.clueId())
                        .doesNotContain(clue.text());
            }
            if (clue.hasFalseVersion() && !sharedLies.contains(clue.clueId())) {
                assertThat(json).as("공유되지 않은 거짓 버전 %s 유출", clue.clueId()).doesNotContain(clue.falseText());
            }
        }
        return view;
    }
}
