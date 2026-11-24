package kr.honestinvestigator.scenario.model;

/** 사건 선택 화면에 공개되는 정보. */
public record CaseMeta(String title, String summary, int difficulty, int estMinutes) {
}
