package kr.honestinvestigator.scenario.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import kr.honestinvestigator.scenario.model.Clue;

/**
 * 단서별 "최소 도달 라운드" 계산.
 *
 * <p>규칙: 단서 c의 선행 단서(requires)를 모두 알아야 c를 조사할 수 있다.
 * 직업 j가 선행 단서 r을 "아는" 방법은 두 가지다.
 * <ul>
 *   <li>직접 발견: j가 r을 볼 수 있으면 r을 찾은 그 라운드에 바로 c로 이어갈 수 있다.</li>
 *   <li>공유받음: 다른 직업이 r을 찾아 리포트로 공유하면, 리포트는 라운드 끝에 공개되므로 다음 라운드부터 안다(+1).</li>
 * </ul>
 * <pre>
 * E[c][j] = max(fromRound(c), max over r in requires(c) of K(r, j))   (j는 c를 볼 수 있는 직업)
 * K(r, j) = min(j가 r을 볼 수 있으면 E[r][j], min_k E[r][k] + 1)
 * earliest(c) = min_j E[c][j]
 * </pre>
 * 행동 포인트(AP) 소모와 내부자의 은닉은 모델링하지 않는다(낙관적 하한).
 */
public final class ClueReachability {

    private static final int UNREACHABLE = Integer.MAX_VALUE;

    private final Map<String, Clue> clues = new LinkedHashMap<>();
    private final Set<String> cyclic = new HashSet<>();
    private final Map<String, Map<String, Integer>> perJob = new HashMap<>();

    private ClueReachability(List<Clue> clueList) {
        clueList.forEach(c -> clues.putIfAbsent(c.clueId(), c));
        findCycles();
        clues.keySet().forEach(this::earliestByJob);
    }

    public static ClueReachability compute(List<Clue> clues) {
        return new ClueReachability(clues);
    }

    /** 누군가 이 단서를 얻을 수 있는 가장 이른 라운드. 얻을 수 없으면 empty. */
    public OptionalInt earliestRound(String clueId) {
        Map<String, Integer> byJob = perJob.get(clueId);
        if (byJob == null) {
            return OptionalInt.empty();
        }
        return toOptional(min(byJob.values()));
    }

    /** 특정 직업이 이 단서를 얻을 수 있는 가장 이른 라운드. */
    public OptionalInt earliestRound(String clueId, String jobId) {
        Map<String, Integer> byJob = perJob.get(clueId);
        if (byJob == null || !byJob.containsKey(jobId)) {
            return OptionalInt.empty();
        }
        return toOptional(byJob.get(jobId));
    }

    /** requires 순환에 포함된 단서 id. */
    public Set<String> cyclicClues() {
        return Collections.unmodifiableSet(cyclic);
    }

    private Map<String, Integer> earliestByJob(String clueId) {
        Map<String, Integer> memo = perJob.get(clueId);
        if (memo != null) {
            return memo;
        }
        Clue clue = clues.get(clueId);
        Map<String, Integer> result = new HashMap<>();
        for (String job : clue.revealedTo()) {
            result.put(job, cyclic.contains(clueId) ? UNREACHABLE : earliestFor(clue, job));
        }
        perJob.put(clueId, result);
        return result;
    }

    private int earliestFor(Clue clue, String job) {
        int earliest = clue.fromRound();
        for (String reqId : clue.requires()) {
            if (!clues.containsKey(reqId)) {
                return UNREACHABLE;
            }
            Map<String, Integer> req = earliestByJob(reqId);
            int best = min(req.values());
            int viaShare = best == UNREACHABLE ? UNREACHABLE : best + 1;
            int direct = req.getOrDefault(job, UNREACHABLE);
            earliest = Math.max(earliest, Math.min(direct, viaShare));
            if (earliest == UNREACHABLE) {
                return UNREACHABLE;
            }
        }
        return earliest;
    }

    private void findCycles() {
        Map<String, Integer> state = new HashMap<>(); // 없음=미방문, 1=방문 중, 2=완료
        for (String id : clues.keySet()) {
            if (!state.containsKey(id)) {
                dfs(id, state, new ArrayList<>());
            }
        }
    }

    private void dfs(String id, Map<String, Integer> state, List<String> stack) {
        state.put(id, 1);
        stack.add(id);
        for (String next : clues.get(id).requires()) {
            if (!clues.containsKey(next)) {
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

    private static int min(Iterable<Integer> values) {
        int m = UNREACHABLE;
        for (int v : values) {
            m = Math.min(m, v);
        }
        return m;
    }

    private static OptionalInt toOptional(int value) {
        return value == UNREACHABLE ? OptionalInt.empty() : OptionalInt.of(value);
    }
}
