package kr.honestinvestigator.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.validation.CaseSolver;
import org.junit.jupiter.api.Test;

/** 실제 샘플 맵/사건이 검증을 모두 통과하고, 모든 단서와 모순에 닿을 수 있다. */
class SampleScenariosTest {

    private final ScenarioCatalog catalog = ScenarioRegistry.load("classpath*:scenarios");

    @Test
    void 샘플_시나리오는_오류도_경고도_없다() {
        assertThat(catalog.formatReport()).isEmpty();
        assertThat(catalog.hasErrors()).isFalse();
        assertThat(catalog.maps()).containsOnlyKeys("cruise_01");
        assertThat(catalog.cases()).containsOnlyKeys("case_001", "case_002");
    }

    @Test
    void 모든_단서와_모순에_닿을_수_있다() {
        for (CaseFile c : catalog.cases().values()) {
            CaseSolver solver = CaseSolver.solve(new CaseIndex(c));
            assertThat(solver.reachableClues()).as(c.caseId()).hasSize(c.clues().size());
            assertThat(solver.breakableContradictions()).as(c.caseId()).hasSize(c.contradictions().size());
        }
    }

    @Test
    void case_001_자백은_겹겹이_열린다() {
        CaseIndex index = new CaseIndex(catalog.cases().get("case_001"));
        // 회장 방 방문을 인정한 말(자백 1)을 다시 깨야 술잔을 함께 들었다는 말(자백 2)이 나온다
        assertThat(index.clue("c1_jeong_drink").orElseThrow().source().contradictionId()).isEqualTo("c1_x_glass");
        assertThat(index.contradiction("c1_x_glass").orElseThrow().statementId()).isEqualTo("c1_jeong_visit");
        assertThat(index.speaker("c1_jeong_drink")).hasValue("jeong_taeo");
    }
}
