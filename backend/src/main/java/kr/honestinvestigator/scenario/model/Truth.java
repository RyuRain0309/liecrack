package kr.honestinvestigator.scenario.model;

import java.util.List;

public record Truth(String culpritNpcId, String motiveId, String methodId, List<TimelineEvent> timeline) {

    public Truth {
        timeline = Lists.orEmpty(timeline);
    }
}
