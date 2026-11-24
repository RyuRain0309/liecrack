package kr.honestinvestigator.scenario.model;

/** 누구에게나 물을 수 있는 기본 질문 주제. */
public enum Topic {
    ALIBI("알리바이", "사건이 일어난 시각에 어디서 무엇을 하고 계셨습니까?"),
    VICTIM("피해자와의 관계", "피해자와는 어떤 사이였습니까?"),
    NIGHT("오늘 밤 본 것", "오늘 밤 이상한 것을 보거나 들으신 적 있습니까?");

    private final String label;
    private final String question;

    Topic(String label, String question) {
        this.label = label;
        this.question = question;
    }

    public String label() {
        return label;
    }

    /** 탐정이 묻는 말. */
    public String question() {
        return question;
    }
}
