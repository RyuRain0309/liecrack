package kr.honestinvestigator.scenario.model;

import java.util.List;

/** 진상. 결과 화면 전까지 클라이언트에 보내지 않는다. */
public record Truth(String culpritNpcId, List<TimelineEvent> timeline, Proof proof, String explanation) {

    public Truth {
        timeline = Lists.orEmpty(timeline);
    }
}
