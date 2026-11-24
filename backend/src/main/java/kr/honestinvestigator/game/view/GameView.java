package kr.honestinvestigator.game.view;

import java.util.List;
import kr.honestinvestigator.game.Game.Progress;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.game.Verdict;
import kr.honestinvestigator.scenario.model.ClueKind;
import kr.honestinvestigator.scenario.model.ProofSlot;
import kr.honestinvestigator.scenario.model.Topic;

/**
 * 클라이언트로 나가는 게임 화면 데이터. 플레이어가 알아도 되는 것만 담는다.
 * 진상, 모순 정답, 인물의 말투 설정, 아직 얻지 못한 단서는 결과 화면(REVEAL) 전까지 들어가지 않는다.
 *
 * @param plan       조사 중일 때만
 * @param accusation 최종 추궁 중일 때만
 * @param reveal     결과 화면에서만
 */
public record GameView(
        String gameId,
        GamePhase phase,
        CaseInfo caseInfo,
        int credibility,
        int maxCredibility,
        boolean aiEnabled,
        PlanView plan,
        List<NoteView> notebook,
        List<PersonView> people,
        List<LogView> log,
        AccusationView accusation,
        RevealView reveal) {

    public record CaseInfo(
            String title,
            String intro,
            String mapName,
            String detectiveName,
            String detectiveDescription,
            String victimName,
            String victimDescription,
            String victimFoundAt,
            String startRoomName) {
    }

    public record PlanView(int cols, int rows, String currentRoomId, List<PlanRoom> rooms) {
    }

    /** @param people 이 방에 있는 인물 npcId */
    public record PlanRoom(
            String roomId,
            String name,
            String description,
            int x,
            int y,
            int w,
            int h,
            List<PlanPoint> points,
            List<String> people) {
    }

    public record PlanPoint(String pointId, String name, String description, Progress progress) {
    }

    /**
     * 수첩의 단서 한 건.
     *
     * @param source       어디서 얻었는지. 예: "VIP 스위트 · 침실", "정태오의 말"
     * @param speakerNpcId 증언이면 말한 인물
     * @param statement    모순을 지적할 수 있는 용의자 증언인지
     * @param broken       모순이 깨진 증언인지(깨지기 전에는 늘 false)
     * @param missed       이 증언에 내밀었다가 헛짚은 증거 id
     */
    public record NoteView(
            String clueId,
            ClueKind kind,
            String title,
            String text,
            String source,
            String speakerNpcId,
            boolean statement,
            boolean broken,
            List<String> missed) {
    }

    /**
     * @param title     용의자는 "용의자", 수사관은 직책
     * @param specialty 감정 분야(수사관만)
     * @param topics    물을 수 있는 기본 주제(용의자와 승무원이 다르다). 승무원에게는 이 밖에 조언 구하기가 있다
     */
    public record PersonView(
            String npcId,
            String name,
            String title,
            String description,
            String roomId,
            String roomName,
            boolean suspect,
            String specialty,
            boolean cleared,
            List<TopicView> topics,
            List<LineView> lines) {
    }

    public record TopicView(Topic topic, String label, Progress progress) {
    }

    public record LineView(boolean detective, String text, List<String> revealed, Line.Mark mark) {
    }

    public record LogView(String text, List<String> clueIds) {
    }

    /** @param lastWrongSlots 바로 전 제출에서 틀린 칸 */
    public record AccusationView(List<Option> suspects, List<SlotView> slots, List<ProofSlot> lastWrongSlots) {
    }

    /** @param cleared 혐의가 풀린 용의자 */
    public record Option(String id, String name, boolean cleared) {
    }

    public record SlotView(ProofSlot slot, String label) {
    }

    /**
     * @param missedLies 깨지 못한 거짓 증언과 그것을 깰 수 있었던 증거
     */
    public record RevealView(
            Verdict.Ending ending,
            boolean solved,
            String culpritName,
            String accusedName,
            String explanation,
            List<TimelineView> timeline,
            List<ProofView> proof,
            int brokenCount,
            int contradictionCount,
            List<MissedLie> missedLies) {
    }

    public record TimelineView(String time, String roomName, String event) {
    }

    public record ProofView(String label, List<String> titles) {
    }

    public record MissedLie(String speakerName, String statementTitle, List<String> evidenceTitles) {
    }
}
