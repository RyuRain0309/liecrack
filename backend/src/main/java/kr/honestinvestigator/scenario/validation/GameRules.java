package kr.honestinvestigator.scenario.validation;

/** 검증기가 강제하는 게임 규칙 수치. */
public final class GameRules {

    /** 맵의 직업 수 = 플레이 인원. */
    public static final int MIN_PLAYERS = 4;
    public static final int MAX_PLAYERS = 5;

    /** 핵심 단서(solutionPath)는 최소 이만큼의 직업에게 공개되어야 한다 (내부자 왜곡 교차 검증용). */
    public static final int MIN_JOBS_PER_SOLUTION_CLUE = 2;

    /** 동기/수법 객관식 선택지 최소 개수. */
    public static final int MIN_CHOICE_OPTIONS = 2;

    private GameRules() {
    }
}
