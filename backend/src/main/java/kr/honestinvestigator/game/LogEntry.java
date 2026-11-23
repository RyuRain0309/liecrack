package kr.honestinvestigator.game;

/**
 * 게임 로그 한 줄.
 *
 * @param jobId 이 기록을 볼 수 있는 직업. null이면 모두에게 공개.
 */
public record LogEntry(int round, String jobId, String text) {

    public boolean visibleTo(String viewerJobId) {
        return jobId == null || jobId.equals(viewerJobId);
    }
}
