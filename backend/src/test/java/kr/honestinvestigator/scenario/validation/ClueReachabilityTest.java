package kr.honestinvestigator.scenario.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.Unlock;
import org.junit.jupiter.api.Test;

class ClueReachabilityTest {

    private static Clue clue(String id, List<String> jobs, List<String> requires, Integer fromRound) {
        Unlock unlock = requires.isEmpty() && fromRound == null ? null : new Unlock(requires, fromRound);
        return new Clue(id, ClueSource.point("p"), jobs, "-", unlock, null, false, null);
    }

    private static Clue clue(String id, List<String> jobs, String... requires) {
        return clue(id, jobs, List.of(requires), null);
    }

    @Test
    void 선행_조건이_없으면_1라운드() {
        var r = ClueReachability.compute(List.of(clue("a", List.of("x"))));
        assertThat(r.earliestRound("a")).hasValue(1);
    }

    @Test
    void fromRound가_있으면_그_라운드부터() {
        var r = ClueReachability.compute(List.of(clue("a", List.of("x"), List.of(), 2)));
        assertThat(r.earliestRound("a")).hasValue(2);
    }

    @Test
    void 같은_직업이_이어서_찾으면_같은_라운드() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x")),
                clue("b", List.of("x"), "a")));
        assertThat(r.earliestRound("b")).hasValue(1);
    }

    @Test
    void 다른_직업에게_공유받아야_하면_다음_라운드() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x")),
                clue("b", List.of("y"), "a")));
        assertThat(r.earliestRound("b")).hasValue(2);
    }

    @Test
    void 직업별로_도달_라운드가_다르다() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x", "y")),
                clue("b", List.of("y", "z"), "a")));
        assertThat(r.earliestRound("b", "y")).hasValue(1); // y는 a를 직접 찾음
        assertThat(r.earliestRound("b", "z")).hasValue(2); // z는 공유받아야 함
        assertThat(r.earliestRound("b")).hasValue(1);
        assertThat(r.earliestRound("b", "x")).isEmpty();   // x는 b를 볼 수 없음
    }

    @Test
    void 다른_직업_연계가_이어지면_라운드가_누적된다() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x")),
                clue("b", List.of("y"), "a"),
                clue("c", List.of("z"), "b")));
        assertThat(r.earliestRound("c")).hasValue(3);
    }

    @Test
    void 선행_단서가_여럿이면_가장_늦은_것을_기다린다() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x")),
                clue("b", List.of("y"), List.of(), 2),
                clue("c", List.of("z"), "a", "b")));
        assertThat(r.earliestRound("c")).hasValue(3); // b(2라운드)를 공유받아 3라운드
    }

    @Test
    void fromRound와_공유_지연이_함께_적용된다() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x"), List.of(), 3),
                clue("b", List.of("y"), List.of("a"), 2)));
        assertThat(r.earliestRound("b")).hasValue(4);
    }

    @Test
    void 순환에_걸린_단서와_그_뒤의_단서는_얻을_수_없다() {
        var r = ClueReachability.compute(List.of(
                clue("a", List.of("x"), "b"),
                clue("b", List.of("x"), "a"),
                clue("c", List.of("x"), "a"),
                clue("d", List.of("x"))));
        assertThat(r.cyclicClues()).containsExactlyInAnyOrder("a", "b");
        assertThat(r.earliestRound("a")).isEmpty();
        assertThat(r.earliestRound("c")).isEmpty();
        assertThat(r.earliestRound("d")).hasValue(1);
    }

    @Test
    void 자기_자신을_요구하면_순환() {
        var r = ClueReachability.compute(List.of(clue("a", List.of("x"), "a")));
        assertThat(r.cyclicClues()).containsExactly("a");
    }

    @Test
    void 없는_선행_단서를_요구하면_얻을_수_없다() {
        var r = ClueReachability.compute(List.of(clue("a", List.of("x"), "ghost")));
        assertThat(r.earliestRound("a")).isEmpty();
        assertThat(r.cyclicClues()).isEmpty();
    }
}
