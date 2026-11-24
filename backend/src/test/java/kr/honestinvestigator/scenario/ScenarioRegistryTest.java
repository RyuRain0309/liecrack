package kr.honestinvestigator.scenario;

import static kr.honestinvestigator.scenario.Fixtures.codes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.validation.IssueCode;
import org.junit.jupiter.api.Test;

class ScenarioRegistryTest {

    @Test
    void 유효한_시나리오_폴더를_읽는다() {
        ScenarioRegistry registry = new ScenarioRegistry("classpath*:fixtures/tiny");
        assertThat(registry.maps()).containsOnlyKeys("tiny_map");
        assertThat(registry.cases()).containsOnlyKeys("tiny_case");
    }

    @Test
    void 오류가_있으면_기동을_실패시킨다() {
        assertThatThrownBy(() -> new ScenarioRegistry("classpath*:fixtures/broken"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broken_case.json")
                .hasMessageContaining("CASE_UNKNOWN_POINT")
                .hasMessageContaining("clues[k_trace].source.pointId");
    }

    @Test
    void 같은_caseId가_두_파일에_있으면_오류() {
        GameMap map = Fixtures.tinyMap();
        CaseFile c = Fixtures.toCase(Fixtures.tinyCaseTree());
        ScenarioCatalog catalog = ScenarioCatalog.build(
                List.of(new Parsed<>("map.json", map, List.of())),
                List.of(new Parsed<>("a.json", c, List.of()), new Parsed<>("b.json", c, List.of())));

        assertThat(catalog.hasErrors()).isTrue();
        assertThat(codes(catalog.issuesBySource().get("a.json"))).isEmpty();
        assertThat(codes(catalog.issuesBySource().get("b.json"))).containsExactly(IssueCode.CATALOG_DUPLICATE_ID);
    }
}
