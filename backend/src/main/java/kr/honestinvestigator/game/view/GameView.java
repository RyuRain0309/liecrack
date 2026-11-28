package kr.honestinvestigator.game.view;

import java.util.List;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.game.Verdict;
import kr.honestinvestigator.scenario.model.ClueKind;
import kr.honestinvestigator.scenario.model.SourceType;

/**
 * 클라이언트로 나가는 게임 화면 데이터. 플레이어가 알아도 되는 것만 담는다.
 * 진상, 모순 정답, 인물의 말투 설정, 아직 얻지 못한 단서는 결과 화면(REVEAL) 전까지 들어가지 않는다.
 *
 * @param plan           조사 중일 때만
 * @param finding        가장 최근에 조사 지점을 살핀 결과(조사 결과 창, 조사한 적이 없으면 null)
 * @param accusation     최종 추궁 중일 때만
 * @param confrontPaused 최후의 반론에서 물러난 뒤 아직 다시 지목하지 않았다(다시 지목하면 누구를 지목할지 처음부터 고른다)
 * @param failed         실패로 끝났고 아직 진상을 보지 않았다(실패 화면: 재도전·진상 보기). 이때는 reveal을 보내지 않는다
 * @param reveal         결과 화면에서만(해결했거나 실패한 뒤 진상 보기를 골랐을 때)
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
        FindingView finding,
        AccusationView accusation,
        boolean confrontPaused,
        boolean failed,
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
            String victimPointId,
            String startRoomName) {
    }

    public record PlanView(int cols, int rows, String currentRoomId, List<PlanRoom> rooms) {
    }

    /** @param people 이 방에 있는 인물 npcId @param adjacent 문으로 이어진 방 id */
    public record PlanRoom(
            String roomId,
            String name,
            String description,
            int x,
            int y,
            int w,
            int h,
            List<String> adjacent,
            List<PlanPoint> points,
            List<String> people) {
    }

    /**
     * @param visited 한 번이라도 조사했는지. "다시 볼 것이 생겼는지"는 보내지 않는다: 무엇을 다시 볼지는 플레이어가 추리한다
     *                (막히면 승무원 조언이 짚어 준다).
     */
    public record PlanPoint(String pointId, String name, String description, boolean visited) {
    }

    /**
     * 수첩의 단서 한 건.
     *
     * @param source       어디서 얻었는지. 예: "VIP 스위트 · 침실", "정태오의 말"
     * @param sourceType   얻은 방법(조사 지점, 대화, 감정, 모순을 깨서 털어놓음). 화면이 단서 그림을 고르는 데 쓴다
     * @param pointId      조사 지점에서 얻었으면 그 지점(그 자리 그림을 보여 준다)
     * @param npcId        대화·감정·자백이면 그 말을 한 사람(얼굴을 보여 준다)
     * @param speakerNpcId 증언이면 말한 인물
     * @param statement    모순을 지적할 수 있는 용의자 증언인지
     * @param broken       모순이 깨진 증언인지(깨지기 전에는 늘 false)
     * @param missed       이 증언에 내밀었다가 헛짚은 증거 id
     * @param about        감정 결과면 감정을 맡긴 단서 id(이미 수첩에 있다). 수첩은 이 결과를 그 단서 아래에 붙인다. 아니면 null
     * @param corrects     모순을 짚어 새로 털어놓은 말이면 고쳐진 원래 증언 id(이미 깨져 수첩에 있다). 수첩은 원래 증언에 줄을 긋고 그 아래 답글처럼 붙인다. 아니면 null
     */
    public record NoteView(
            String clueId,
            ClueKind kind,
            String title,
            String text,
            String source,
            SourceType sourceType,
            String pointId,
            String npcId,
            String speakerNpcId,
            boolean statement,
            boolean broken,
            List<String> missed,
            String about,
            String corrects) {
    }

    /**
     * @param title     용의자는 "용의자", 수사관은 직책
     * @param specialty 감정 분야(수사관만)
     * @param met         말을 나눈 적이 있는지. 처음 보는 사람이면 화면이 이름·프로필을 숨기고 말을 걸 때 자기소개(INTRO)를 청한다
     * @param missed      [모순 지적]으로 이 사람에게 내밀었다가 헛짚은 증거 id(다시 내밀 수 없다)
     * @param suggestions 채팅 입력창 위에 띄우는 추천 질문: 처음 보는 사람이면 맨 앞에 자기소개, 기본 주제(용의자와 승무원이 다르다),
     *                    승무원은 끝에 조언 구하기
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
            boolean met,
            List<SuggestionView> suggestions,
            List<LineView> lines,
            List<String> missed) {
    }

    /**
     * 추천 질문 하나. 누르면 대화(talk)의 suggestion으로 id를 보낸다.
     * 이미 그 답을 얻은 주제(직접 물어서 얻었어도)와 얻을 것 없이 한 번 물어본 주제는 보내지 않는다.
     *
     * @param id       주제 이름(ALIBI 등), INTRO(자기소개) 또는 ADVICE(조언 구하기)
     * @param question 탐정이 하는 말(칩에 그대로 보인다)
     */
    public record SuggestionView(String id, String question) {
    }

    public record LineView(boolean detective, String text, List<String> revealed, Line.Mark mark) {
    }

    /**
     * 조사 지점을 살핀 결과.
     *
     * @param seq     몇 번째로 살핀 것인지(1부터). 화면이 새 결과인지 가린다
     * @param text    "이름 조사:" 머리 뒤에 단서마다 발견 장면과 "· 본문", 끝에 아직 얻을 수 없는 단서의 실마리
     * @param clueIds 이번에 새로 얻은 단서
     */
    public record FindingView(int seq, String pointId, String text, List<String> clueIds) {
    }

    /**
     * 범인 지목 장면.
     *
     * @param lines   지금까지 대결에서 오간 말(물러났다가 다시 왔으면 앞선 대결의 말도)
     * @param confront 지금 맞서는 대결. 지목하기 전에는 null
     */
    public record AccusationView(List<Option> suspects, List<ConfrontLineView> lines, ConfrontView confront) {
    }

    /**
     * @param npcId 말한 인물(탐정이면 null)
     * @param claim 지목당한 사람이 내세운 반론(지금 반론이면 대사창의 반론 칸에 따로 보인다)
     */
    public record ConfrontLineView(String npcId, String text, Line.Mark mark, boolean claim) {
    }

    /** @param cleared 혐의가 풀린 용의자 */
    public record Option(String id, String name, boolean cleared) {
    }

    /**
     * 최후의 반론 대결. 지금 반론까지만 담는다(다음 반론과 정답 증거는 보내지 않는다).
     * 범인이 아닌 사람과 맞설 때도 범인의 첫 반론과 같은 번호·이름표·반론 수로 보내, 지목이 맞았는지 드러내지 않는다.
     *
     * @param number 지금 반론 번호(1부터)
     * @param claim  지목당한 사람의 지금 반론
     * @param missed 지금 반론에 내밀었다가 헛짚은 증거 id
     */
    public record ConfrontView(String accusedId, String accusedName, String label, int number, int total,
                               String claim, List<String> missed) {
    }

    /**
     * @param retries    실패한 뒤 조사로 돌아가 다시 한 횟수
 * @param culpritId  범인 npcId(결과 화면에서 얼굴을 찾는 데 쓴다)
     * @param accusedId  지목한 사람 npcId(지목하지 못하고 끝났으면 null)
     * @param missedLies 깨지 못한 거짓 증언과 그것을 깰 수 있었던 증거
     */
    public record RevealView(
            Verdict.Ending ending,
            boolean solved,
            int retries,
            String culpritId,
            String culpritName,
            String accusedId,
            String accusedName,
            String confession,
            String explanation,
            List<TimelineView> timeline,
            List<RebuttalView> rebuttals,
            int brokenCount,
            int contradictionCount,
            List<MissedLie> missedLies) {
    }

    /** @param npcId 그 일을 한 인물(피해자나 여럿이 한 일이면 null) */
    public record TimelineView(String time, String npcId, String roomName, String event) {
    }

    /** 결과 화면: 최후의 반론과 그것을 깰 수 있었던 단서 제목 */
    public record RebuttalView(String label, String claim, List<String> titles) {
    }

    public record MissedLie(String speakerName, String statementTitle, List<String> evidenceTitles) {
    }
}
