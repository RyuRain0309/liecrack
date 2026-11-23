package kr.honestinvestigator.scenario.validation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** 검증기 내부에서 이슈를 모으는 도우미. */
final class IssueCollector {

    private final List<ValidationIssue> issues = new ArrayList<>();

    void add(IssueCode code, String path, String message) {
        issues.add(new ValidationIssue(code, path, message));
    }

    /** id 중복을 찾아 보고하고, 처음 등장한 id 집합을 돌려준다. */
    <T> Set<String> uniqueIds(Collection<T> items, Function<T, String> idOf, IssueCode code, String path) {
        Set<String> seen = new HashSet<>();
        for (T item : items) {
            String id = idOf.apply(item);
            if (!seen.add(id)) {
                add(code, path, "id '%s'가 중복됨".formatted(id));
            }
        }
        return seen;
    }

    List<ValidationIssue> issues() {
        return List.copyOf(issues);
    }
}
