package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;
import kr.honestinvestigator.game.ChallengeState;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.PointStatus;
import kr.honestinvestigator.game.SharedEntry;
import kr.honestinvestigator.game.view.GameView.ReportedClue;
import kr.honestinvestigator.scenario.Fixtures;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** 최소 사건(fixtures/tiny)으로 화면 데이터 구성을 확인한다. 모든 단계에서 유출 검사를 함께 한다. */
class GameViewMapperTest {

    private static Game newGame(ObjectNode tree, String player, String insider) {
        return new Game("g", Fixtures.toCase(tree), Fixtures.tinyMap(), 5, player, insider, new Random(7));
    }

    private static GameView view(Game game) {
        return LeakCheck.assertNoLeak(game);
    }

    private static GameView.PlanRoom room(GameView.PlanView plan, String roomId) {
        return plan.rooms().stream().filter(r -> r.roomId().equals(roomId)).findFirst().orElseThrow();
    }

    private static ReportedClue reported(GameView v, String jobId, String clueId) {
        return v.reports().stream().filter(r -> r.jobId().equals(jobId))
                .flatMap(r -> r.clues().stream()).filter(c -> c.clueId().equals(clueId)).findFirst().orElseThrow();
    }

    @Test
    void 사건_소개에는_공개_정보와_내_직업만_있다() {
        GameView v = view(newGame(Fixtures.tinyCaseTree(), "job_a", "job_d"));
        assertThat(v.phase()).isEqualTo(GamePhase.CASE_INTRO);
        assertThat(v.player().jobId()).isEqualTo("job_a");
        assertThat(v.plan()).isNull();
        assertThat(v.notebook()).isEmpty();
        assertThat(v.reports()).isEmpty();
        assertThat(v.voteOptions()).isNull();
        assertThat(v.caseInfo().jobs()).extracting(GameView.JobView::bot).containsExactly(false, true, true, true);
        assertThat(v.caseInfo().victim().foundAt()).isEqualTo("시작 · 시작 포인트");
    }

    @Test
    void 조사_화면에는_평면도와_내_직업이_조사할_수_있는_지점만_보인다() {
        Game game = newGame(Fixtures.tinyCaseTree(), "job_a", "job_d");
        game.start();
        game.move("r_mid");
        GameView v = view(game);

        assertThat(v.player().ap()).isEqualTo(5);
        assertThat(v.player().interviewLabel()).isEqualTo("A 질문");
        assertThat(v.plan().currentRoomId()).isEqualTo("r_mid");
        assertThat(v.plan().rooms()).extracting(GameView.PlanRoom::roomId).containsExactly("r_start", "r_mid", "r_end");
        assertThat(room(v.plan(), "r_mid").points()).isEmpty();
        assertThat(room(v.plan(), "r_start").points()).extracting(GameView.PointView::pointId).containsExactly("p_start");
        assertThat(LeakCheck.json(v)).doesNotContain("p_mid");
        assertThat(v.reports()).isEmpty(); // 봇이 찾은 것은 리포트 전까지 보이지 않는다
    }

    @Test
    void 회의에서는_리포트가_직업별로_보이고_다른_직업_것에만_이의를_걸_수_있다() {
        Game game = newGame(Fixtures.tinyCaseTree(), "job_a", "job_d");
        game.start();
        game.investigate("p_start");
        game.endTurn();
        assertThat(view(game).reportCandidates()).extracting(GameView.NoteView::clueId).containsExactly("k1");
        game.submitReport(List.of("k1"));
        GameView v = view(game);

        assertThat(v.phase()).isEqualTo(GamePhase.MEETING);
        assertThat(v.challengesLeft()).isEqualTo(2);
        assertThat(v.reports()).filteredOn(GameView.ReportView::mine).extracting(GameView.ReportView::jobId)
                .containsExactly("job_a");
        assertThat(reported(v, "job_a", "k1").challengeable()).isFalse();
        assertThat(reported(v, "job_b", "k1").challengeable()).isTrue();
        assertThat(v.notebook()).extracting(GameView.NoteView::isPublic).containsExactly(true);
    }

    @Test
    void 거짓_보고는_밝혀지기_전까지_거짓_내용으로_보이고_밝혀지면_진실과_원래_내용이_보인다() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        Fixtures.clue(tree, "k1").set("revealedTo", Fixtures.strings("job_b"));
        Game game = newGame(tree, "job_c", "job_b");
        game.start();
        game.endTurn();
        game.submitReport(List.of());

        ReportedClue lie = reported(view(game), "job_b", "k1");
        assertThat(lie.text()).isEqualTo("단서 k1 거짓");
        assertThat(lie.state()).isEqualTo(ChallengeState.NONE);
        assertThat(lie.retractedText()).isNull();

        game.challenge(lie.entryId());
        ReportedClue exposed = reported(view(game), "job_b", "k1");
        assertThat(exposed.text()).isEqualTo("단서 k1 본문");
        assertThat(exposed.retractedText()).isEqualTo("단서 k1 거짓");
        assertThat(exposed.state()).isEqualTo(ChallengeState.EXPOSED);
        assertThat(exposed.challengeable()).isFalse();
    }

    @Test
    void 연계로_새로_열린_지점은_NEW_LEAD로_보인다() {
        Game game = newGame(Fixtures.tinyCaseTree(), "job_c", "job_d");
        game.start();
        game.move("r_end");
        game.investigate("p_end"); // 아직 k1을 모른다
        game.endTurn();
        game.submitReport(List.of());     // job_b 가 k1을 진짜로 공유
        game.proceed();
        assertThat(room(view(game).plan(), "r_end").points())
                .extracting(GameView.PointView::status).containsExactly(PointStatus.NEW_LEAD);
    }

    @Test
    void 결과에서만_진실과_내부자와_거짓말이_공개된다() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        Fixtures.clue(tree, "k1").set("revealedTo", Fixtures.strings("job_b"));
        Game game = newGame(tree, "job_c", "job_b");
        game.start();
        for (int i = 0; i < 3; i++) {
            game.endTurn();
            game.submitReport(game.reportCandidates("job_c"));
            view(game);
            game.proceed();
        }
        GameView vote = view(game);
        assertThat(vote.voteOptions().insiderCandidates()).extracting(GameView.OptionView::id)
                .containsExactly("job_a", "job_b", "job_d");

        game.accuse("n_culprit", "m_right", "x_wrong", "job_b");
        GameView.RevealView reveal = view(game).reveal();
        assertThat(reveal.investigatorsWin()).isTrue();
        assertThat(reveal.insider().answer()).isEqualTo("B");
        assertThat(reveal.insider().correct()).isTrue();
        assertThat(reveal.bonusCount()).isEqualTo(2);
        assertThat(reveal.maxBonus()).isEqualTo(3);
        assertThat(reveal.lies()).extracting(GameView.LieView::claimed).contains("단서 k1 거짓");
        assertThat(reveal.lies()).allMatch(l -> !l.exposed());
        assertThat(reveal.solution().getFirst().knownRound()).isNull(); // k1 진실은 끝내 몰랐다
    }

    @Test
    void 로그에는_공개_기록과_내_기록만_보인다() {
        Game game = newGame(Fixtures.tinyCaseTree(), "job_a", "job_d");
        game.start();
        assertThat(view(game).log()).noneMatch(GameView.LogView::mine); // 봇 행동은 안 보인다
        game.investigate("p_start");
        assertThat(view(game).log()).anyMatch(GameView.LogView::mine);
    }

    @Test
    void 리포트_항목_번호는_엔진과_같다() {
        Game game = newGame(Fixtures.tinyCaseTree(), "job_a", "job_d");
        game.start();
        game.endTurn();
        game.submitReport(List.of());
        List<Integer> engineIds = game.sharedEntries().stream().map(SharedEntry::entryId).toList();
        List<Integer> viewIds = view(game).reports().stream().flatMap(r -> r.clues().stream())
                .map(ReportedClue::entryId).toList();
        assertThat(viewIds).containsExactlyElementsOf(engineIds);
    }
}
