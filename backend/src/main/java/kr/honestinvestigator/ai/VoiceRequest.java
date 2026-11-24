package kr.honestinvestigator.ai;

import java.util.List;

/**
 * 인물에게 자유 질문을 할 때 AI에 넘기는 재료. 그 인물이 아는 것 중 지금 말해도 되는 것만 담는다.
 * 진상, 범인 여부, 아직 깨지 않은 모순의 자백, 다른 인물의 증언은 넣지 않는다.
 *
 * @param said       이미 한 말(어긋나지 않게)
 * @param revealable 질문이 닿으면 털어놓을 수 있는 말. 주제 버튼으로 얻을 수 있는 것과 같은 집합
 * @param history    최근 대화(오래된 것부터)
 */
public record VoiceRequest(
        String npcName,
        String npcTitle,
        String npcDescription,
        String persona,
        boolean suspect,
        String setting,
        String detectiveName,
        List<Fact> said,
        List<Fact> revealable,
        List<Turn> history,
        String message) {

    public VoiceRequest {
        said = List.copyOf(said);
        revealable = List.copyOf(revealable);
        history = List.copyOf(history);
    }

    /**
     * @param gist 한 줄 요지(단서 제목). 돌려 말해도 같은 내용인지 알아보게 돕는다
     * @param note 덧붙일 설명. 예: 증거로 반박당해 번복한 말
     */
    public record Fact(String id, String gist, String text, String note) {
    }

    public record Turn(boolean detective, String text) {
    }
}
