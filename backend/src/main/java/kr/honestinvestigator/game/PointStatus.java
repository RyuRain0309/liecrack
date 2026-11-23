package kr.honestinvestigator.game;

/** 직업별 조사 포인트/NPC 상태. */
public enum PointStatus {
    /** 아직 조사(대화)하지 않음. 단서가 있는지는 알려 주지 않는다. */
    NOT_VISITED,
    /** 조사했고, 지금 더 얻을 것이 없음. */
    VISITED,
    /** 조사했지만 그 뒤 연계 해금으로 새로 얻을 것이 생김. */
    NEW_LEAD
}
