package kr.honestinvestigator.scenario.model;

import java.util.List;

/**
 * 진상. 결과 화면 전까지 클라이언트에 보내지 않는다(최후의 반론은 대결 중 지금 반론까지만 보낸다).
 *
 * @param rebuttals  범인을 지목하면 차례로 나오는 최후의 반론
 * @param confession 마지막 반론까지 깨졌을 때의 자백
 */
public record Truth(String culpritNpcId, List<TimelineEvent> timeline, List<Rebuttal> rebuttals, String confession,
                    String explanation) {

    public Truth {
        timeline = Lists.orEmpty(timeline);
        rebuttals = Lists.orEmpty(rebuttals);
    }
}
