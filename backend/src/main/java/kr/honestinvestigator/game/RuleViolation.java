package kr.honestinvestigator.game;

/** 규칙 위반 코드. API 오류 응답의 code로 나간다. */
public enum RuleViolation {
    WRONG_PHASE,
    UNKNOWN_ROOM,
    UNKNOWN_POINT,
    UNKNOWN_NPC,
    /** 수첩에 없는 단서를 내밀거나 물었다 */
    CLUE_NOT_IN_NOTEBOOK,
    /** 모순 지적 대상이 용의자의 증언이 아니다 */
    NOT_A_STATEMENT,
    /** 이미 깨진 증언 */
    ALREADY_BROKEN,
    /** 같은 증언에 같은 증거를 이미 내밀었다(벌점 없이 거절) */
    ALREADY_TRIED,
    /** 증언 자신을 증거로 내밀었다 */
    SAME_CLUE,
    NOT_A_SUSPECT,
    /** 그 인물에게 물을 수 없는 주제(용의자와 승무원의 기본 질문이 다르다) */
    WRONG_TOPIC,
    NOT_AN_INVESTIGATOR,
    /** 최종 추궁에서 칸을 다 채우지 않았다 */
    INCOMPLETE_ACCUSATION,
    /** 자유 질문을 쓸 수 없다(AI 미연결) */
    AI_UNAVAILABLE,
    /** 게임당 자유 질문 상한을 넘었다 */
    AI_LIMIT,
    /** 자유 질문이 비었거나 너무 길다 */
    BAD_MESSAGE,
    /** AI가 대답하지 못했다(네트워크, 인증, 거절 등). 횟수는 차감하지 않는다 */
    AI_ERROR
}
