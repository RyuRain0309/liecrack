package kr.honestinvestigator.game.view;

import java.util.List;
import kr.honestinvestigator.game.ChallengeState;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.PointStatus;

/**
 * 클라이언트에 보내는 화면 데이터. 플레이어가 알아도 되는 것만 담는다.
 * 사건의 진실(범인/동기/수법/타임라인), 내부자의 정체, 어떤 보고가 거짓인지는 REVEAL의 {@code reveal}에만 들어간다.
 * 이의 제기로 거짓이 밝혀진 보고만 예외로 그 자리에서 진실을 보여 준다.
 *
 * @param plan             INVESTIGATE에서만: 배 평면도와 내 위치, 내 직업이 조사할 수 있는 지점
 * @param notebook         플레이어가 직접 찾은 단서
 * @param reports          공개된 리포트(라운드·직업별). 거짓 보고는 밝혀지기 전까지 거짓 내용 그대로 보인다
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
        PlayerView player,
        PlanView plan,
        List<NoteView> notebook,
        List<ReportView> reports,
        List<NoteView> reportCandidates,
        int challengesLeft,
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

    /** @param bot 봇이 맡은 직업이면 true */
    public record JobView(String jobId, String name, String description, boolean bot) {
    }

    /**
     * @param interviewLabel    이 직업의 대화 버튼 문구
     * @param interviewQuestion 이 직업이 인물에게 묻는 말
     */
    public record PlayerView(
            String jobId,
            String jobName,
            String jobDescription,
            int ap,
            String interviewLabel,
            String interviewQuestion) {
    }

    /** 배 평면도. 봇의 위치는 담지 않는다. */
    public record PlanView(int cols, int rows, String currentRoomId, List<PlanRoom> rooms) {
    }

    /** 평면도의 방 하나. points는 플레이어 직업이 조사할 수 있는 지점만. */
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

    /**
     * 플레이어가 찾은 단서.
     *
     * @param round    찾은 라운드
     * @param isPublic 진짜 내용이 리포트로 공개됐는지
     */
    public record NoteView(String clueId, String text, String source, int round, boolean isPublic) {
    }

    public record ReportView(int round, String jobId, String jobName, boolean mine, List<ReportedClue> clues) {
    }

    /**
     * 리포트로 공유된 단서 하나.
     *
     * @param text          공유된 내용. 거짓 보고가 밝혀졌으면 진실
     * @param retractedText 거짓으로 밝혀진 경우 원래 보고됐던 거짓 내용, 아니면 null
     * @param challengeable 지금 이의를 제기할 수 있는지
     */
    public record ReportedClue(
            int entryId,
            String clueId,
            String text,
            String source,
            ChallengeState state,
            String retractedText,
            boolean challengeable) {
    }

    /** @param mine 플레이어 본인의 기록이면 true, 공개 기록이면 false */
    public record LogView(int round, String text, boolean mine) {
    }

    /** @param insiderCandidates 내부자로 지목할 수 있는 직업(봇) */
    public record VoteOptions(
            List<OptionView> suspects,
            List<OptionView> motives,
            List<OptionView> methods,
            List<OptionView> insiderCandidates) {
    }

    public record OptionView(String id, String text) {
    }

    public record RevealView(
            boolean investigatorsWin,
            int bonusCount,
            int maxBonus,
            Verdict culprit,
            Verdict motive,
            Verdict method,
            Verdict insider,
            List<LieView> lies,
            List<TimelineView> timeline,
            List<SolutionClueView> solution) {
    }

    /** 지목한 답과 정답. */
    public record Verdict(String chosen, String answer, boolean correct) {
    }

    /** 내부자의 거짓 보고 하나. */
    public record LieView(int round, String source, String claimed, String truth, boolean exposed) {
    }

    public record TimelineView(String time, String place, String event) {
    }

    /**
     * @param knownRound 플레이어가 진짜 내용을 알게 된 가장 이른 라운드(직접 찾음 또는 공개). 끝내 몰랐으면 null
     */
    public record SolutionClueView(String text, String source, Integer knownRound) {
    }
}
