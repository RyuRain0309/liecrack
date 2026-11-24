package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.game.Person;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.TimelineEvent;
import tools.jackson.databind.json.JsonMapper;

/**
 * 화면 데이터가 플레이어가 알면 안 되는 것을 담고 있지 않은지 검사한다(결과 화면 전까지).
 * <ul>
 *   <li>진상: 범인 표시, 설명, 타임라인, 입증 정답</li>
 *   <li>수첩에 없는 단서의 id와 본문</li>
 *   <li>깨지 않은 모순의 반응 대사</li>
 *   <li>인물의 말투 설정(AI용), 아직 하지 않은 반박 대사</li>
 * </ul>
 */
public final class LeakCheck {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final GameViewMapper MAPPER = new GameViewMapper();

    private LeakCheck() {
    }

    public static void assertNoLeak(Game g) {
        assertNoLeak(g, MAPPER.toView(g, false));
    }

    public static void assertNoLeak(Game g, GameView view) {
        if (g.phase() == GamePhase.REVEAL) {
            return;
        }
        String json = JSON.writeValueAsString(view);
        CaseFile c = g.caseFile();

        assertThat(json).as("진상·정답 필드").doesNotContain(
                "\"culpritNpcId\"", "\"culpritName\"", "\"proof\"", "\"explanation\"", "\"persona\"", "\"evidence\"");
        assertThat(json).doesNotContain(c.truth().explanation());
        for (TimelineEvent e : c.truth().timeline()) {
            assertThat(json).doesNotContain(e.event());
        }
        for (Clue clue : c.clues()) {
            if (!g.knows(clue.clueId())) {
                assertThat(json).as("얻지 않은 단서 id").doesNotContain("\"" + clue.clueId() + "\"");
                assertThat(json).as("얻지 않은 단서 본문").doesNotContain(clue.text());
            }
        }
        for (Contradiction x : c.contradictions()) {
            if (!g.brokenContradictions().contains(x.contradictionId())) {
                assertThat(json).as("깨지 않은 모순의 반응").doesNotContain(x.reaction());
                assertThat(json).doesNotContain(x.contradictionId());
            }
        }
        // 최후의 반론: 아직 나오지 않은 반론과 자백, 정답 증거 목록은 나가지 않는다
        assertThat(json).doesNotContain("\"rebuttals\"", c.truth().confession());
        var rebuttals = c.truth().rebuttals();
        int shown = g.phase() == GamePhase.CONFRONT ? g.rebuttalIndex() : -1;
        for (int i = shown + 1; i < rebuttals.size(); i++) {
            assertThat(json).as("아직 안 나온 반론").doesNotContain(rebuttals.get(i).claim());
        }
        for (int i = Math.max(shown, 0); i < rebuttals.size(); i++) {
            assertThat(json).as("아직 안 깬 반론의 대답").doesNotContain(rebuttals.get(i).reply());
        }
        for (Person p : g.people().values()) {
            assertThat(json).doesNotContain(p.persona());
            boolean missed = g.conversation(p.npcId()).stream()
                    .anyMatch(l -> l.mark() == Line.Mark.MISS);
            if (p.retort() != null && !missed) {
                assertThat(json).as("하지 않은 반박 대사").doesNotContain(p.retort());
            }
        }
    }
}
