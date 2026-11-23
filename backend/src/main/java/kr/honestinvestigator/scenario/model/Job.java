package kr.honestinvestigator.scenario.model;

/** 수사팀 직업. 맵마다 정의된다. */
public record Job(String jobId, String name, String description, Interview interview) {
}
