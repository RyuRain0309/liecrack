package kr.honestinvestigator.game;

/** 이의 제기 한 번의 결과. */
public record ChallengeResult(int entryId, boolean wasFalse, String text) {
}
