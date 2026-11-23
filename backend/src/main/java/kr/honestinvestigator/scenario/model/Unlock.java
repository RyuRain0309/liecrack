package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 단서 해금 조건.
 * <ul>
 *   <li>{@code requires}: 이 단서들을 모두 "알아야" 조사할 수 있다. 안다 = 본인이 발견했거나 리포트로 공유받음.</li>
 *   <li>{@code fromRound}: 이 라운드부터 조사할 수 있다(생략 시 1).</li>
 * </ul>
 */
public record Unlock(List<String> requires, Integer fromRound) {

    public Unlock {
        requires = Lists.orEmpty(requires);
    }
}
