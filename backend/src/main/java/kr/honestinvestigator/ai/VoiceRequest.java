package kr.honestinvestigator.ai;

import java.util.List;

/**
 * 인물에게 말을 걸 때 AI에 넘기는 재료. 그 인물이 아는 것 중 지금 말해도 되는 것만 담는다.
 * 진상, 범인 여부, 아직 깨지 않은 모순의 자백, 다른 인물의 증언은 넣지 않는다.
 * 두 가지로 쓴다: 자유 질문(AI가 revealable에서 털어놓을 것을 고른다)과
 * 말투 입히기(deliver에 대본으로 정해진 대답이 있고, AI는 그 내용을 인물 말투로 옮기기만 한다. revealable은 비어 있다).
 * 범인으로 지목당해 맞서는 중(accusation)에도 같은 두 가지로 쓰되, 털어놓을 말은 없다. 그 사람이 범인인지는 담지 않는다.
 *
 * @param said       이미 한 말(어긋나지 않게)
 * @param revealable 질문이 닿으면 털어놓을 수 있는 말. 추천 질문으로 얻을 수 있는 것과 같은 집합
 * @param history    최근 대화(오래된 것부터)
 * @param deliver    대본으로 정해진 이번 대답(추천 질문·단서 첨부·대결에서 받아친 말). 비어 있지 않으면 말투 입히기
 * @param accusation 범인으로 지목당해 맞서는 중이면 그 반론과 방금 내민 증거(아니면 null)
 * @param shown      조사 중 탐정이 보여 준 단서(단서를 붙여 물었거나, 모순이라며 내밀었다가 헛짚은 증거). 없으면 null.
 *                   이미 수첩에 있는 것이라 그대로 넣는다. 적힌 기록은 사실로 받아들이게 한다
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
        String message,
        List<Fact> deliver,
        Accusation accusation,
        Fact shown) {

    public VoiceRequest {
        said = List.copyOf(said);
        revealable = List.copyOf(revealable);
        history = List.copyOf(history);
        deliver = List.copyOf(deliver);
    }

    /** 탐정이 보여 준 단서가 없는 요청. */
    public VoiceRequest(String npcName, String npcTitle, String npcDescription, String persona, boolean suspect,
                        String setting, String detectiveName, List<Fact> said, List<Fact> revealable, List<Turn> history,
                        String message, List<Fact> deliver, Accusation accusation) {
        this(npcName, npcTitle, npcDescription, persona, suspect, setting, detectiveName, said, revealable, history,
                message, deliver, accusation, null);
    }

    /** 대본 대사에 말투 입히기 또는 자유 질문(지목 장면이 아니다). */
    public VoiceRequest(String npcName, String npcTitle, String npcDescription, String persona, boolean suspect,
                        String setting, String detectiveName, List<Fact> said, List<Fact> revealable, List<Turn> history,
                        String message, List<Fact> deliver) {
        this(npcName, npcTitle, npcDescription, persona, suspect, setting, detectiveName, said, revealable, history,
                message, deliver, null);
    }

    /** 자유 질문(대본으로 정해진 대답이 없다). */
    public VoiceRequest(String npcName, String npcTitle, String npcDescription, String persona, boolean suspect,
                        String setting, String detectiveName, List<Fact> said, List<Fact> revealable, List<Turn> history,
                        String message) {
        this(npcName, npcTitle, npcDescription, persona, suspect, setting, detectiveName, said, revealable, history,
                message, List.of());
    }

    /** 탐정이 보여 준 단서를 더한 요청. */
    public VoiceRequest withShown(Fact fact) {
        return new VoiceRequest(npcName, npcTitle, npcDescription, persona, suspect, setting, detectiveName, said,
                revealable, history, message, deliver, accusation, fact);
    }

    /** 대본 대사에 말투만 입히는 요청인지. */
    public boolean voiceOnly() {
        return !deliver.isEmpty();
    }

    /** 범인으로 지목당해 맞서는 중인지. */
    public boolean accused() {
        return accusation != null;
    }

    /**
     * 지목당한 사람이 맞서는 상황. 범인인지, 반론을 깰 증거가 무엇인지는 담지 않는다.
     *
     * @param claim 지목당한 뒤 지금 내세우는 반론(이미 한 말)
     * @param shown 탐정이 방금 내민 증거(말만 했으면 null)
     */
    public record Accusation(String claim, Fact shown) {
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
