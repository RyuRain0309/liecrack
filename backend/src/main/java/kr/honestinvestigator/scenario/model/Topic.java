package kr.honestinvestigator.scenario.model;

import java.util.Arrays;
import java.util.List;

/**
 * 기본 질문 주제. 용의자와 동료 승무원에게 묻는 질문이 다르다.
 * 승무원에게는 이 밖에 "조언 구하기"(게임이 상황을 보고 정하는 힌트)가 따로 있다.
 */
public enum Topic {
    ALIBI("알리바이", "사건이 일어난 시각에 어디서 무엇을 하고 계셨습니까?", true),
    VICTIM("피해자와의 관계", "피해자와는 어떤 사이였습니까?", true),
    NIGHT("오늘 밤 본 것", "오늘 밤 이상한 것을 보거나 들으신 적 있습니까?", true),
    DUTY("근무 중 본 것", "오늘 밤 근무하시면서 눈에 띈 일이 있었습니까?", false),
    PASSENGERS("승객들 이야기", "승객들 사이에 무슨 이야기가 돌던가요?", false);

    private final String label;
    private final String question;
    private final boolean forSuspects;

    Topic(String label, String question, boolean forSuspects) {
        this.label = label;
        this.question = question;
        this.forSuspects = forSuspects;
    }

    public String label() {
        return label;
    }

    /** 탐정이 묻는 말. */
    public String question() {
        return question;
    }

    /** 이 주제를 물을 수 있는 쪽: 용의자면 true, 승무원이면 false. */
    public boolean forSuspects() {
        return forSuspects;
    }

    /** 용의자/승무원에게 물을 수 있는 주제(선언 순서). */
    public static List<Topic> forPerson(boolean suspect) {
        return Arrays.stream(values()).filter(t -> t.forSuspects == suspect).toList();
    }
}
