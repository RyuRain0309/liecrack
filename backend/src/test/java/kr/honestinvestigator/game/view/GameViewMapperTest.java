package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.PointStatus;
import kr.honestinvestigator.game.view.GameView.NoteOrigin;
import kr.honestinvestigator.game.view.GameView.NoteView;
import kr.honestinvestigator.scenario.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 최소 사건(fixtures/tiny)으로 화면 데이터 구성을 확인한다. 모든 단계에서 유출 검사를 함께 한다. */
class GameViewMapperTest {

    private Game game;

    @BeforeEach
    void setUp() {
        game = new Game("g1", Fixtures.toCase(Fixtures.tinyCaseTree()), Fixtures.tinyMap(), 5);
    }

    private GameView view() {
        return LeakCheck.assertNoLeak(game);
    }

    private void finishRound() {
        while (game.phase() == GamePhase.INVESTIGATE) {
            game.endTurn();
        }
        while (game.phase() == GamePhase.REPORT) {
            game.submitReport(game.reportCandidates(game.activeJobId()));
        }
    }

    @Test
    void 사건_소개_단계에는_공개_정보만_있다() {
        GameView v = view();
        assertThat(v.phase()).isEqualTo(GamePhase.CASE_INTRO);
        assertThat(v.turn()).isNull();
        assertThat(v.plan()).isNull();
        assertThat(v.notebook()).isEmpty();
        assertThat(v.voteOptions()).isNull();
        assertThat(v.caseInfo().victim().foundAt()).isEqualTo("시작 · 시작 포인트");
        assertThat(v.caseInfo().suspects()).extracting(GameView.SuspectView::roomName).containsExactly("중간", "끝");
        assertThat(v.caseInfo().jobs()).hasSize(4);
    }

    @Test
    void 조사_화면에는_평면도와_내_직업이_조사할_수_있는_지점만_보인다() {
        game.start();
        game.move("r_mid"); // job_a: p_mid 는 b,c 전용
        GameView v = view();

        assertThat(v.turn().jobId()).isEqualTo("job_a");
        assertThat(v.turn().ap()).isEqualTo(5); // 이동은 무료
        assertThat(v.turn().interviewLabel()).isEqualTo("A 질문");
        GameView.PlanView plan = v.plan();
        assertThat(plan.cols()).isEqualTo(3);
        assertThat(plan.rows()).isEqualTo(1);
        assertThat(plan.currentRoomId()).isEqualTo("r_mid");
        assertThat(plan.rooms()).extracting(GameView.PlanRoom::roomId).containsExactly("r_start", "r_mid", "r_end");
        assertThat(room(plan, "r_mid").points()).isEmpty();
        assertThat(room(plan, "r_mid").npcs()).extracting(GameView.NpcView::npcId).containsExactly("n_culprit");
        assertThat(room(plan, "r_start").points()).extracting(GameView.PointView::pointId).containsExactly("p_start");
        assertThat(room(plan, "r_end").x()).isEqualTo(2);
        assertThat(LeakCheck.json(v)).doesNotContain("p_mid");
    }

    private static GameView.PlanRoom room(GameView.PlanView plan, String roomId) {
        return plan.rooms().stream().filter(r -> r.roomId().equals(roomId)).findFirst().orElseThrow();
    }

    @Test
    void 수첩에는_내가_찾은_단서와_공유받은_단서가_구분되어_보인다() {
        game.start();
        game.investigate("p_start"); // job_a: k1
        assertThat(view().notebook()).extracting(NoteView::clueId).containsExactly("k1");
        game.endTurn();              // job_b 차례: 아직 k1을 모른다
        assertThat(view().notebook()).isEmpty();

        finishRound();               // job_a 가 k1 공유
        game.endTurn();              // 2라운드 job_b
        NoteView shared = view().notebook().getFirst();
        assertThat(shared.origin()).isEqualTo(NoteOrigin.SHARED);
        assertThat(shared.sharedBy()).isEqualTo("A");
        assertThat(shared.round()).isEqualTo(1);
        assertThat(shared.source()).isEqualTo("시작 · 시작 포인트");
    }

    @Test
    void 리포트_단계에는_공유할_수_있는_단서와_공개된_리포트가_보인다() {
        game.start();
        game.investigate("p_start");
        while (game.phase() == GamePhase.INVESTIGATE) {
            game.endTurn();
        }
        GameView v = view();
        assertThat(v.phase()).isEqualTo(GamePhase.REPORT);
        assertThat(v.turn().jobId()).isEqualTo("job_a");
        assertThat(v.reportCandidates()).extracting(NoteView::clueId).containsExactly("k1");
        assertThat(v.plan()).isNull();

        game.submitReport(List.of("k1"));
        assertThat(view().reports()).isEmpty(); // 모두 제출 전에는 공개되지 않는다
        while (game.phase() == GamePhase.REPORT) {
            game.submitReport(List.of());
        }
        assertThat(view().reports()).hasSize(4);
        assertThat(view().reports().getFirst().clues()).extracting(GameView.ReportedClue::clueId).containsExactly("k1");
    }

    @Test
    void 연계로_새로_열린_포인트는_NEW_LEAD로_보인다() {
        game.start();
        game.investigate("p_start");        // job_a: k1
        game.endTurn();
        game.endTurn();                     // job_c
        game.move("r_mid");
        game.move("r_end");
        game.investigate("p_end");          // 아직 없음
        finishRound();
        game.endTurn();
        game.endTurn();                     // 2라운드 job_c
        assertThat(room(view().plan(), "r_end").points())
                .extracting(GameView.PointView::status).containsExactly(PointStatus.NEW_LEAD);
    }

    @Test
    void 로그는_공개_기록과_내_기록만_보인다() {
        game.start();
        game.investigate("p_start");
        assertThat(view().log()).anyMatch(GameView.LogView::mine);
        game.endTurn();
        assertThat(view().log()).noneMatch(GameView.LogView::mine);
    }

    @Test
    void 결과_단계에서만_진실이_공개된다() {
        game.start();
        game.investigate("p_start");
        finishRound();
        finishRound();
        finishRound();
        GameView vote = view();
        assertThat(vote.phase()).isEqualTo(GamePhase.FINAL_VOTE);
        assertThat(vote.voteOptions().suspects()).hasSize(2);
        assertThat(vote.notebook()).extracting(NoteView::clueId).containsExactly("k1"); // 공개된 단서만

        game.accuse("n_culprit", "m_wrong", "x_right");
        GameView.RevealView reveal = view().reveal();
        assertThat(reveal.investigatorsWin()).isTrue();
        assertThat(reveal.culprit().answer()).isEqualTo("범인");
        assertThat(reveal.motive().correct()).isFalse();
        assertThat(reveal.timeline()).hasSize(1);
        assertThat(reveal.solution()).extracting(GameView.SolutionClueView::sharedRound).containsExactly(1, null, null);
    }
}
