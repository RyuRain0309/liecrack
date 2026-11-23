package kr.honestinvestigator.game;

/** 공유된 리포트 항목의 이의 제기 상태. */
public enum ChallengeState {
    /** 이의 제기를 받지 않음 */
    NONE,
    /** 이의 제기 결과 사실로 확인됨 */
    CONFIRMED,
    /** 이의 제기 결과 거짓으로 밝혀짐. 이제 진실이 공개된다 */
    EXPOSED
}
