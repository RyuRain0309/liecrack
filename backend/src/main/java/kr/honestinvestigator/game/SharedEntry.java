package kr.honestinvestigator.game;

/**
 * 리포트로 공개된 단서 하나.
 *
 * @param entryId      게임 안에서 유일한 번호(이의 제기 대상 지정용)
 * @param falseVersion 거짓 버전으로 공유했는지. 서버 전용: REVEAL 전에는 화면에 내보내지 않는다
 */
public record SharedEntry(int entryId, int round, String jobId, String clueId, boolean falseVersion,
                          ChallengeState state) {

    /** 이 항목으로 모두가 단서의 진짜 내용을 알게 되는지(진짜로 공유했거나, 거짓이 밝혀졌거나). */
    public boolean revealsTruth() {
        return !falseVersion || state == ChallengeState.EXPOSED;
    }

    SharedEntry withState(ChallengeState next) {
        return new SharedEntry(entryId, round, jobId, clueId, falseVersion, next);
    }
}
