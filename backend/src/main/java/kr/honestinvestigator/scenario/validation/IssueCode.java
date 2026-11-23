package kr.honestinvestigator.scenario.validation;

import static kr.honestinvestigator.scenario.validation.Severity.ERROR;
import static kr.honestinvestigator.scenario.validation.Severity.WARNING;

/** 검증 이슈 코드. README의 "검증 규칙" 표와 1:1로 대응한다. */
public enum IssueCode {

    // --- 파일/구조 ---
    PARSE_ERROR(ERROR, "JSON 문법 오류"),
    SCHEMA_VIOLATION(ERROR, "JSON Schema 위반(필수 필드, 타입, id 형식 등)"),
    CATALOG_DUPLICATE_ID(ERROR, "여러 파일에 같은 mapId/caseId가 있음"),

    // --- 맵 ---
    MAP_JOB_COUNT(ERROR, "직업 수(=인원)가 허용 범위를 벗어남"),
    MAP_DUPLICATE_ID(ERROR, "jobId/roomId/pointId 중복"),
    MAP_UNKNOWN_START_ROOM(ERROR, "startRoomId가 없는 방을 가리킴"),
    MAP_UNKNOWN_ADJACENT_ROOM(ERROR, "adjacent가 없는 방을 가리킴"),
    MAP_SELF_ADJACENT(ERROR, "방이 자기 자신과 인접"),
    MAP_ADJACENCY_NOT_SYMMETRIC(ERROR, "A→B 연결이 있는데 B→A 연결이 없음"),
    MAP_ROOM_UNREACHABLE(ERROR, "시작 방에서 갈 수 없는 방"),
    MAP_UNKNOWN_JOB(ERROR, "조사 포인트의 jobs가 없는 직업을 가리킴"),
    MAP_JOB_WITHOUT_POINT(WARNING, "조사할 수 있는 포인트가 하나도 없는 직업"),
    MAP_LAYOUT_OVERLAP(ERROR, "평면도에서 방이 겹침"),
    MAP_ADJACENT_ROOMS_APART(WARNING, "인접한 방인데 평면도에서 변이 맞닿지 않음"),

    // --- 사건: 참조 무결성 ---
    CASE_UNKNOWN_MAP(ERROR, "mapId가 없는 맵을 가리킴"),
    CASE_DUPLICATE_ID(ERROR, "clueId/npcId/선택지 id 중복"),
    CASE_UNKNOWN_POINT(ERROR, "맵에 없는 조사 포인트 참조"),
    CASE_UNKNOWN_NPC(ERROR, "용의자 목록에 없는 NPC 참조"),
    CASE_UNKNOWN_ROOM(ERROR, "맵에 없는 방 참조"),
    CASE_UNKNOWN_JOB(ERROR, "맵에 없는 직업 참조"),
    CASE_JOB_CANNOT_INVESTIGATE_POINT(ERROR, "revealedTo 직업이 해당 조사 포인트를 조사할 수 없음(맵의 point.jobs에 없음)"),
    CASE_UNKNOWN_CLUE(ERROR, "없는 단서 참조(requires/solutionPath)"),
    CASE_UNLOCK_CYCLE(ERROR, "requires가 순환함"),
    CASE_FROM_ROUND_OUT_OF_RANGE(ERROR, "fromRound가 사건 라운드 수보다 큼"),
    CASE_UNKNOWN_OPTION(ERROR, "truth의 motiveId/methodId가 선택지에 없음"),
    CASE_TOO_FEW_OPTIONS(ERROR, "동기/수법 선택지가 너무 적음"),
    CASE_NPC_NO_ANSWER(WARNING, "인물에게 어떤 직업의 질문에 대한 답변 대사가 없음"),

    // --- 사건: 풀이 가능성 ---
    CASE_SOLUTION_DUPLICATE(ERROR, "solutionPath에 같은 단서가 중복"),
    CASE_SOLUTION_RED_HERRING(ERROR, "solutionPath에 레드헤링 단서가 있음"),
    CASE_SOLUTION_TOO_FEW_JOBS(ERROR, "핵심 단서를 볼 수 있는 직업이 너무 적음"),
    CASE_SOLUTION_NOT_POINTING_CULPRIT(ERROR, "solutionPath 중 범인을 가리키는 단서가 없음"),
    CASE_SOLUTION_POINTS_ELSEWHERE(ERROR, "solutionPath 단서가 범인이 아닌 NPC를 가리킴"),
    CASE_CLUE_UNREACHABLE(ERROR, "어떤 순서로도 얻을 수 없는 단서"),
    CASE_SOLUTION_TOO_LATE(ERROR, "핵심 단서의 최소 도달 라운드가 사건 라운드 수를 넘음"),
    CASE_JOB_WITHOUT_CLUE(ERROR, "받을 수 있는 단서가 하나도 없는 직업"),
    CASE_JOB_WITHOUT_SOLUTION_CLUE(WARNING, "핵심 단서를 하나도 볼 수 없는 직업"),
    CASE_JOB_CANNOT_LIE(WARNING, "거짓 버전(falseText)이 있는 단서를 하나도 볼 수 없는 직업. 이 직업이 내부자면 거짓말을 못 함");

    private final Severity severity;
    private final String description;

    IssueCode(Severity severity, String description) {
        this.severity = severity;
        this.description = description;
    }

    public Severity severity() {
        return severity;
    }

    public String description() {
        return description;
    }
}
