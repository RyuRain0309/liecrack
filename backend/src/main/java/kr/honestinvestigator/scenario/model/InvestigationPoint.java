package kr.honestinvestigator.scenario.model;

/** 조사 지점. 탐정은 모든 지점을 조사할 수 있다. */
public record InvestigationPoint(String pointId, String name, String description) {
}
