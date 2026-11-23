package kr.honestinvestigator.scenario.model;

import java.util.List;

/** JSON에서 생략된 배열을 빈 리스트로 다루기 위한 도우미. */
final class Lists {

    private Lists() {
    }

    static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : List.copyOf(list);
    }
}
