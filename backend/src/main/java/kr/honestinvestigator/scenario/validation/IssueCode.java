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
    MAP_DUPLICATE_ID(ERROR, "roomId/pointId/수사관 npcId 중복"),
    MAP_UNKNOWN_START_ROOM(ERROR, "startRoomId가 없는 방을 가리킴"),
    MAP_UNKNOWN_ADJACENT_ROOM(ERROR, "adjacent가 없는 방을 가리킴"),
    MAP_SELF_ADJACENT(ERROR, "방이 자기 자신과 인접"),
    MAP_ADJACENCY_NOT_SYMMETRIC(ERROR, "A→B 연결이 있는데 B→A 연결이 없음"),
    MAP_ROOM_UNREACHABLE(ERROR, "시작 방에서 갈 수 없는 방"),
    MAP_UNKNOWN_ROOM(ERROR, "수사관이 없는 방에 있음"),
    MAP_LAYOUT_OVERLAP(ERROR, "평면도에서 방이 겹침"),
    MAP_ADJACENT_ROOMS_APART(WARNING, "인접한 방인데 평면도에서 변이 맞닿지 않음"),

    // --- 사건: 참조 무결성 ---
    CASE_UNKNOWN_MAP(ERROR, "mapId가 없는 맵을 가리킴"),
    CASE_DUPLICATE_ID(ERROR, "clueId/npcId/contradictionId 중복, 또는 용의자 id가 맵의 수사관 id와 겹침"),
    CASE_UNKNOWN_POINT(ERROR, "맵에 없는 조사 지점 참조"),
    CASE_UNKNOWN_NPC(ERROR, "용의자/수사관 목록에 없는 인물 참조(범인과 defenses의 인물은 용의자여야 함)"),
    CASE_UNKNOWN_ROOM(ERROR, "맵에 없는 방 참조"),
    CASE_UNKNOWN_CLUE(ERROR, "없는 단서 참조(requires/about/input/모순/반론)"),
    CASE_UNKNOWN_CONTRADICTION(ERROR, "BREAK 출처가 없는 모순을 가리킴"),
    CASE_ANALYST_NOT_INVESTIGATOR(ERROR, "감정(ANALYSIS) 담당이 수사관이 아님"),
    CASE_TOPIC_NOT_FOR_NPC(ERROR, "그 인물에게 물을 수 없는 주제(용의자: ALIBI/VICTIM/NIGHT, 승무원: DUTY/PASSENGERS)"),
    CASE_BREAK_CLUE_REQUIRES(ERROR, "BREAK 출처 단서에 requires가 있음(모순을 깨는 순간 바로 털어놓아야 함)"),
    CASE_CONTRADICTION_NOT_SUSPECT_TESTIMONY(ERROR, "모순 대상이 용의자의 증언(TESTIMONY)이 아님"),
    CASE_CONTRADICTION_SELF_EVIDENCE(ERROR, "모순의 증거에 대상 증언 자신이 들어 있음"),
    CASE_CONTRADICTION_DUPLICATE_TARGET(ERROR, "같은 증언을 대상으로 하는 모순이 둘 이상"),
    CASE_CULPRIT_CLEARED(ERROR, "범인의 모순에 clears(혐의 풀림)가 붙어 있음"),
    CASE_DEFENSE_MISMATCH(ERROR, "범인이 아닌 용의자마다 지목당했을 때의 반론(defenses)이 하나씩 있지 않음(빠짐, 중복, 범인의 것)"),

    // --- 사건: 풀이 가능성 ---
    CASE_UNLOCK_CYCLE(ERROR, "requires/about/input/증언 의존이 순환함"),
    CASE_CLUE_UNREACHABLE(ERROR, "어떤 순서로도 얻을 수 없는 단서"),
    CASE_CONTRADICTION_UNREACHABLE(ERROR, "증언이나 증거를 얻을 수 없어 깰 수 없는 모순"),
    CASE_REBUTTAL_UNREACHABLE(ERROR, "최후의 반론을 깰 단서를 하나도 얻을 수 없음"),
    CASE_CULPRIT_UNBREAKABLE(WARNING, "범인의 증언 중 깰 수 있는 모순이 하나도 없음"),
    CASE_NPC_SILENT(WARNING, "인물에게서 얻을 수 있는 단서(대화/감정)가 하나도 없음"),
    CASE_POINT_TEXT_UNUSED(WARNING, "보일 일이 없는 before/found 문장(조사 지점 단서가 아니거나, 선행 단서 없이 before만 있음)"),
    CASE_TOPIC_UNANSWERED(WARNING, "기본 질문에 대답(그 주제의 단서나 replies)이 없어 회피 대사로 넘어감"),
    CASE_REPLY_UNUSED(WARNING, "쓰일 일이 없는 replies(같은 인물·주제에 단서 대답이 있거나 대답이 둘 이상)");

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
