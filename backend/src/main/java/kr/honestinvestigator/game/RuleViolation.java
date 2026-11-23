package kr.honestinvestigator.game;

/** 플레이어 행동이 규칙에 어긋날 때의 사유 코드. */
public enum RuleViolation {
    WRONG_PHASE,
    NO_AP,
    UNKNOWN_ROOM,
    NOT_ADJACENT,
    UNKNOWN_POINT,
    POINT_NOT_HERE,
    POINT_NOT_FOR_JOB,
    UNKNOWN_NPC,
    NPC_NOT_HERE,
    CLUE_NOT_REPORTABLE,
    UNKNOWN_OPTION
}
