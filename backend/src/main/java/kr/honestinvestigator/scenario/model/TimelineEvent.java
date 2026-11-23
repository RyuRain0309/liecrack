package kr.honestinvestigator.scenario.model;

/** 실제 사건 경과. {@code npcId}, {@code roomId}는 생략 가능. */
public record TimelineEvent(String time, String npcId, String roomId, String event) {
}
