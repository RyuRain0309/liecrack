package kr.honestinvestigator.scenario.model;

/** 사건 선택 화면에 공개되는 정보. 인원 수는 맵의 직업 수에서 파생된다. */
public record CaseMeta(String title, String summary, int difficulty, int estMinutes, int rounds) {
}
