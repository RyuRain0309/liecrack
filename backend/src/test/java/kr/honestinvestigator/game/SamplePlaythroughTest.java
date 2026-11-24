package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.ProofSlot;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.Topic;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 샘플 사건을 엔진의 공개 행동만으로 끝까지 푼다.
 * 플레이어는 모든 곳을 조사하고, 모두에게 모든 것을 묻고, 승무원에게 조언을 구하고, 모든 단서를 감정 의뢰한다.
 * 모순은 정답 조합만 내민다(사건 데이터를 아는 풀이기). 신뢰도를 잃지 않고 해결해야 한다.
 */
public class SamplePlaythroughTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");

    /** 각 행동 뒤에 호출된다(화면 데이터 유출 검사 등을 끼워 넣는 자리). */
    public static Game solve(String caseId, Consumer<Game> afterEachAction) {
        CaseFile c = CATALOG.cases().get(caseId);
        Game g = new Game("play-" + caseId, c, CATALOG.maps().get(c.mapId()));
        g.start();
        afterEachAction.accept(g);

        int before = -1;
        while (g.notebook().size() != before || breakable(g, c) != null) {
            before = g.notebook().size();
            for (Room room : g.map().rooms()) {
                for (InvestigationPoint p : room.investigationPoints()) {
                    g.investigate(p.pointId());
                    afterEachAction.accept(g);
                }
            }
            for (String npcId : g.people().keySet()) {
                if (!g.person(npcId).suspect()) {
                    g.advise(npcId);
                    afterEachAction.accept(g);
                }
                for (Topic topic : Topic.forPerson(g.person(npcId).suspect())) {
                    g.ask(npcId, topic);
                    afterEachAction.accept(g);
                }
                for (String clueId : g.notebook()) {
                    g.askAbout(npcId, clueId);
                    afterEachAction.accept(g);
                    if (!g.person(npcId).suspect()) {
                        g.analyze(npcId, clueId);
                        afterEachAction.accept(g);
                    }
                }
            }
            for (Contradiction x = breakable(g, c); x != null; x = breakable(g, c)) {
                String evidence = x.evidence().stream().filter(g::knows).findFirst().orElseThrow();
                assertThat(g.contradict(x.statementId(), evidence)).isTrue();
                afterEachAction.accept(g);
            }
        }

        g.beginAccusation();
        afterEachAction.accept(g);
        Map<ProofSlot, String> proof = new EnumMap<>(ProofSlot.class);
        for (ProofSlot slot : ProofSlot.values()) {
            List<String> accepted = c.truth().proof().accepted(slot);
            proof.put(slot, accepted.stream().filter(g::knows).findFirst().orElseThrow());
        }
        g.accuse(c.truth().culpritNpcId(), proof);
        afterEachAction.accept(g);
        return g;
    }

    private static Contradiction breakable(Game g, CaseFile c) {
        for (Contradiction x : c.contradictions()) {
            if (g.knows(x.statementId()) && !g.isBroken(x.statementId())
                    && x.evidence().stream().anyMatch(g::knows)) {
                return x;
            }
        }
        return null;
    }

    @ParameterizedTest
    @ValueSource(strings = {"case_001", "case_002"})
    void 샘플_사건을_신뢰도를_잃지_않고_해결한다(String caseId) {
        Game g = solve(caseId, game -> { });
        CaseFile c = CATALOG.cases().get(caseId);

        assertThat(g.verdict().solved()).isTrue();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(g.notebook()).hasSize(c.clues().size());
        assertThat(g.brokenContradictions()).hasSize(c.contradictions().size());
        // 함정 용의자는 혐의가 풀리고, 범인은 끝까지 풀리지 않는다
        assertThat(g.isCleared(c.truth().culpritNpcId())).isFalse();
        assertThat(c.contradictions().stream().filter(x -> x.clears()).count()).isGreaterThanOrEqualTo(2);
    }
}
