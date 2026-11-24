package kr.honestinvestigator.scenario.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.honestinvestigator.scenario.model.CaseIndex;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.ClueSource;
import kr.honestinvestigator.scenario.model.Contradiction;

/**
 * 풀이 가능성 계산. 탐정이 할 수 있는 모든 행동을 반복해 얻을 수 있는 단서와 깰 수 있는 모순을 구한다(고정점).
 * <ul>
 *   <li>POINT: 언제든 조사 가능</li>
 *   <li>TALK: 주제 질문은 언제든, about 질문은 그 단서를 가지고 있을 때</li>
 *   <li>ANALYSIS: 건넬 단서(input)를 가지고 있을 때</li>
 *   <li>BREAK: 그 모순의 증언과 증거 중 하나를 가지고 있을 때</li>
 * </ul>
 * 모든 경우에 {@code requires}가 먼저 충족되어야 한다. 맵 참조(지점/인물이 실재하는지)는 보지 않으므로,
 * 참조가 깨진 단서·모순은 호출하는 쪽이 {@code blocked}로 넘긴다.
 */
public final class CaseSolver {

    private final CaseIndex index;
    private final Set<String> known = new LinkedHashSet<>();
    private final Set<String> broken = new LinkedHashSet<>();
    private final Set<String> cyclic = new LinkedHashSet<>();
    private final Set<String> blocked;

    private CaseSolver(CaseIndex index, Set<String> blocked) {
        this.index = index;
        this.blocked = blocked;
        findCycles();
        solve();
    }

    public static CaseSolver solve(CaseIndex index) {
        return new CaseSolver(index, Set.of());
    }

    /** @param blocked 어떤 경우에도 얻을 수 없는 단서 id와 깰 수 없는 모순 id(참조 오류 등) */
    public static CaseSolver solve(CaseIndex index, Set<String> blocked) {
        return new CaseSolver(index, Set.copyOf(blocked));
    }

    /** 얻을 수 있는 단서 id(얻는 순서). */
    public Set<String> reachableClues() {
        return Collections.unmodifiableSet(known);
    }

    public boolean reachable(String clueId) {
        return known.contains(clueId);
    }

    /** 깰 수 있는 모순 id. */
    public Set<String> breakableContradictions() {
        return Collections.unmodifiableSet(broken);
    }

    /** requires/about/input/증언 의존이 순환하는 단서 id. */
    public Set<String> cyclicClues() {
        return Collections.unmodifiableSet(cyclic);
    }

    private void solve() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Clue c : index.clues().values()) {
                if (!known.contains(c.clueId()) && !blocked.contains(c.clueId())
                        && known.containsAll(c.requires()) && available(c.source())) {
                    known.add(c.clueId());
                    changed = true;
                }
            }
            for (Contradiction x : index.caseFile().contradictions()) {
                if (!broken.contains(x.contradictionId()) && !blocked.contains(x.contradictionId())
                        && known.contains(x.statementId())
                        && x.evidence().stream().anyMatch(known::contains)) {
                    broken.add(x.contradictionId());
                    changed = true;
                }
            }
        }
    }

    private boolean available(ClueSource s) {
        return switch (s.type()) {
            case POINT -> true;
            case TALK -> s.about() == null || known.contains(s.about());
            case ANALYSIS -> known.contains(s.input());
            case BREAK -> broken.contains(s.contradictionId());
        };
    }

    /** 반드시 먼저 있어야 하는 단서(AND 의존). 모순의 증거는 OR라서 넣지 않는다. */
    private List<String> mustHave(Clue c) {
        List<String> deps = new ArrayList<>(c.requires());
        ClueSource s = c.source();
        switch (s.type()) {
            case TALK -> {
                if (s.about() != null) {
                    deps.add(s.about());
                }
            }
            case ANALYSIS -> deps.add(s.input());
            case BREAK -> index.contradiction(s.contradictionId()).ifPresent(x -> deps.add(x.statementId()));
            case POINT -> {
            }
        }
        return deps;
    }

    private void findCycles() {
        Map<String, Integer> state = new HashMap<>(); // 없음=미방문, 1=방문 중, 2=완료
        for (String id : index.clues().keySet()) {
            if (!state.containsKey(id)) {
                dfs(id, state, new ArrayList<>());
            }
        }
    }

    private void dfs(String id, Map<String, Integer> state, List<String> stack) {
        state.put(id, 1);
        stack.add(id);
        for (String next : mustHave(index.clues().get(id))) {
            if (!index.clues().containsKey(next)) {
                continue;
            }
            Integer s = state.get(next);
            if (s == null) {
                dfs(next, state, stack);
            } else if (s == 1) {
                cyclic.addAll(stack.subList(stack.indexOf(next), stack.size()));
            }
        }
        stack.removeLast();
        state.put(id, 2);
    }
}
