package kr.honestinvestigator.scenario.validation;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.strings;
import static kr.honestinvestigator.scenario.Fixtures.tinyCaseTree;
import static kr.honestinvestigator.scenario.Fixtures.toCase;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import kr.honestinvestigator.scenario.Fixtures;
import kr.honestinvestigator.scenario.model.CaseIndex;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class CaseSolverTest {

    private static CaseSolver solve(ObjectNode tree) {
        return CaseSolver.solve(new CaseIndex(toCase(tree)));
    }

    @Test
    void 모든_단서와_모순에_닿는다() {
        CaseSolver solver = CaseSolver.solve(new CaseIndex(Fixtures.tinyCase()));
        assertThat(solver.reachableClues()).containsExactlyInAnyOrder(
                "k_body", "k_cause", "k_trace", "k_motive", "k_alibi", "k_other", "k_doc_note", "k_confess");
        assertThat(solver.breakableContradictions()).containsExactly("x_alibi");
        assertThat(solver.cyclicClues()).isEmpty();
    }

    @Test
    void 감정으로만_열리는_단서는_감정_대상이_있어야_한다() {
        ObjectNode tree = tinyCaseTree();
        // 시신을 얻을 수 없게 하면(아무도 모르는 단서를 요구) 사인 감정, 흔적, 모순이 모두 막힌다
        clue(tree, "k_body").set("requires", strings("k_confess"));
        CaseSolver solver = solve(tree);
        assertThat(solver.reachableClues()).containsExactlyInAnyOrder("k_motive", "k_alibi", "k_other");
        assertThat(solver.breakableContradictions()).isEmpty();
    }

    @Test
    void 자백은_모순을_깨야만_나온다() {
        ObjectNode tree = tinyCaseTree();
        // 증거를 둘 다 막으면 자백도 없다
        CaseSolver solver = CaseSolver.solve(new CaseIndex(toCase(tree)), Set.of("k_trace", "k_doc_note"));
        assertThat(solver.reachable("k_confess")).isFalse();
        assertThat(solver.reachable("k_alibi")).isTrue();
    }

    @Test
    void 모순의_증거는_하나만_있어도_된다() {
        CaseSolver solver = CaseSolver.solve(new CaseIndex(Fixtures.tinyCase()), Set.of("k_doc_note"));
        assertThat(solver.breakableContradictions()).containsExactly("x_alibi");
        assertThat(solver.reachable("k_confess")).isTrue();
    }

    @Test
    void 순환을_찾는다() {
        ObjectNode tree = tinyCaseTree();
        clue(tree, "k_body").set("requires", strings("k_trace"));
        assertThat(solve(tree).cyclicClues()).containsExactlyInAnyOrder("k_body", "k_cause", "k_trace");
    }
}
