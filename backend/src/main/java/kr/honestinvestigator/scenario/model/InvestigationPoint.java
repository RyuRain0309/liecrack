package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 조사 포인트. {@code jobs}에 있는 직업에게만 보이고 조사할 수 있다.
 */
public record InvestigationPoint(String pointId, String name, String description, List<String> jobs) {

    public InvestigationPoint {
        jobs = Lists.orEmpty(jobs);
    }
}
