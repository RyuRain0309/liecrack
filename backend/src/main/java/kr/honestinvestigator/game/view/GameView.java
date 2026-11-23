package kr.honestinvestigator.game.view;

import java.util.List;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.PointStatus;

/**
 * 클라이언트에 보내는 화면 데이터. 지금 차례인 직업이 알아도 되는 것만 담는다.
 * 사건의 진실(범인/동기/수법/타임라인)은 REVEAL 단계의 {@code reveal}에만 들어간다.
 *
 * @param turn             INVESTIGATE/REPORT에서 지금 차례인 직업, 그 외 null
 * @param plan             INVESTIGATE에서만: 배 평면도와 내 위치, 내 직업이 조사할 수 있는 지점
 * @param notebook         차례인 직업이 아는 단서. FINAL_VOTE/REVEAL에서는 공개된 단서
 * @param reportCandidates REPORT에서만: 공유할 수 있는 단서
 * @param voteOptions      FINAL_VOTE/REVEAL에서만
 * @param reveal           REVEAL에서만
 */
public record GameView(
        String gameId,
        GamePhase phase,
        int round,
        int rounds,
        int apPerRound,
        CaseInfo caseInfo,
        TurnView turn,
        PlanView plan,
        List<NoteView> notebook,
        List<ReportView> reports,
        List<NoteView> reportCandidates,
        List<LogView> log,
        VoteOptions voteOptions,
        RevealView reveal) {

    public record CaseInfo(
            String caseId,
            String title,
            String intro,
            VictimView victim,
            List<SuspectView> suspects,
            List<JobView> jobs,
            String startRoomName) {
    }

    public record VictimView(String name, String description, String foundAt) {
    }

    public record SuspectView(String npcId, String name, String description, String roomName) {
    }

    public record JobView(String jobId, String name, String description) {
    }

    /**
     * @param interviewLabel    이 직업의 대화 버튼 문구
     * @param interviewQuestion 이 직업이 인물에게 묻는 말
     */
    public record TurnView(
            String jobId,
            String jobName,
            String jobDescription,
            int ap,
            int turnNumber,
            int totalTurns,
            String interviewLabel,
            String interviewQuestion) {
    }

    /**
     * 배 평면도. 다른 직업의 위치는 담지 않는다.
     *
     * @param cols/rows 격자 크기
     */
    public record PlanView(int cols, int rows, String currentRoomId, List<PlanRoom> rooms) {
    }

    /** 평면도의 방 하나. points는 차례인 직업이 조사할 수 있는 지점만. */
    public record PlanRoom(
            String roomId,
            String name,
            String description,
            int x,
            int y,
            int w,
            int h,
            List<PointView> points,
            List<NpcView> npcs) {
    }

    public record PointView(String pointId, String name, String description, PointStatus status) {
    }

    public record NpcView(String npcId, String name, PointStatus status) {
    }

    public enum NoteOrigin {
        /** 차례인 직업이 직접 찾음 */
        MINE,
        /** 다른 직업의 리포트로 공유받음 */
        SHARED
    }

    /**
     * @param round    찾은 라운드(MINE) 또는 공개된 라운드(SHARED)
     * @param sharedBy SHARED일 때 공유한 직업 이름
     * @param isPublic 리포트로 공개된 단서인지
     */
    public record NoteView(
            String clueId,
            String text,
            String source,
            int round,
            NoteOrigin origin,
            String sharedBy,
            boolean isPublic) {
    }

    public record ReportView(int round, String jobId, String jobName, List<ReportedClue> clues) {
    }

    public record ReportedClue(String clueId, String text, String source) {
    }

    /** @param mine 차례인 직업의 개인 기록이면 true, 공개 기록이면 false */
    public record LogView(int round, String text, boolean mine) {
    }

    public record VoteOptions(List<OptionView> suspects, List<OptionView> motives, List<OptionView> methods) {
    }

    public record OptionView(String id, String text) {
    }

    public record RevealView(
            boolean investigatorsWin,
            int bonusCount,
            Verdict culprit,
            Verdict motive,
            Verdict method,
            List<TimelineView> timeline,
            List<SolutionClueView> solution) {
    }

    /** 지목한 답과 정답. */
    public record Verdict(String chosen, String answer, boolean correct) {
    }

    public record TimelineView(String time, String place, String event) {
    }

    /** @param sharedRound 리포트로 공개된 라운드. 끝내 공개되지 않았으면 null */
    public record SolutionClueView(String text, String source, Integer sharedRound) {
    }
}
