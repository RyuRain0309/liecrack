package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.honestinvestigator.scenario.Fixtures;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/**
 * 최소 사건(fixtures/tiny)으로 규칙을 확인한다.
 * <pre>
 * r_start(p_start[a,b]) - r_mid(p_mid[b,c], n_culprit) - r_end(p_end[c,d,a], n_other)
 * k1 @p_start [a,b]
 * k2 @p_mid   [b,c] requires k1
 * k3 @p_end   [c,d] requires k1
 * k4 NPC n_other [a,d] (레드헤링)
 * 차례: job_a → job_b → job_c → job_d, 3라운드, AP 5
 * </pre>
 */
class GameTest {

    private Game game;

    @BeforeEach
    void setUp() {
        game = new Game("g1", Fixtures.toCase(Fixtures.tinyCaseTree()), Fixtures.tinyMap(), 5);
    }

    private static void assertViolation(ThrowingCallable call, RuleViolation violation) {
        assertThatThrownBy(call).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(violation));
    }

    /** 남은 차례를 모두 넘겨 REPORT로 간다. */
    private void finishInvestigation() {
        while (game.phase() == GamePhase.INVESTIGATE) {
            game.endTurn();
        }
    }

    /** 각 직업이 찾은 단서를 전부(true) 또는 하나도 안(false) 공유한다. */
    private void reportAll(boolean share) {
        while (game.phase() == GamePhase.REPORT) {
            String job = game.activeJobId();
            game.submitReport(share ? game.reportCandidates(job) : List.of());
        }
    }

    private void skipRound() {
        finishInvestigation();
        reportAll(true);
    }

    @Test
    void 시작하면_1라운드_첫_직업_차례() {
        assertThat(game.phase()).isEqualTo(GamePhase.CASE_INTRO);
        assertThat(game.activeJobId()).isNull();

        game.start();

        assertThat(game.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(game.round()).isEqualTo(1);
        assertThat(game.activeJobId()).isEqualTo("job_a");
        assertThat(game.apOf("job_a")).isEqualTo(5);
        assertThat(game.roomOf("job_a")).isEqualTo("r_start");
    }

    @Test
    void 조사_단계가_아니면_행동할_수_없다() {
        assertViolation(() -> game.move("r_mid"), RuleViolation.WRONG_PHASE);
        assertViolation(game::endTurn, RuleViolation.WRONG_PHASE);
        assertViolation(() -> game.submitReport(List.of()), RuleViolation.WRONG_PHASE);
        assertViolation(() -> game.accuse("n_culprit", "m_right", "x_right"), RuleViolation.WRONG_PHASE);
    }

    @Test
    void 어느_방이든_행동_없이_이동하고_지나간_경로가_기록된다() {
        game.start();
        assertViolation(() -> game.move("r_nowhere"), RuleViolation.UNKNOWN_ROOM);

        ActionResult r = game.move("r_end"); // r_start 와 인접하지 않은 방

        assertThat(game.roomOf("job_a")).isEqualTo("r_end");
        assertThat(game.apOf("job_a")).isEqualTo(5);
        assertThat(r.text()).isEqualTo("시작 → 중간 → 끝으로 이동했다.");
        assertThat(game.logFor("job_a").getLast().text()).isEqualTo(r.text());
    }

    @Test
    void 같은_방으로_이동하면_아무_일도_없다() {
        game.start();
        int logSize = game.logFor("job_a").size();
        assertThat(game.move("r_start").text()).contains("이미");
        assertThat(game.logFor("job_a")).hasSize(logSize);
    }

    @Test
    void AP는_조사와_대화에만_쓰고_다_쓰면_이동만_할_수_있다() {
        game.start();
        for (int i = 0; i < 5; i++) {
            game.investigate("p_start");
        }
        assertThat(game.apOf("job_a")).isZero();
        assertViolation(() -> game.investigate("p_start"), RuleViolation.NO_AP);
        game.move("r_mid");
        assertViolation(() -> game.talk("n_culprit"), RuleViolation.NO_AP);
        assertThat(game.roomOf("job_a")).isEqualTo("r_mid");
    }

    @Test
    void 같은_방의_자기_직업_포인트만_조사할_수_있다() {
        game.start(); // job_a @ r_start
        assertViolation(() -> game.investigate("p_mid"), RuleViolation.POINT_NOT_HERE);
        assertViolation(() -> game.investigate("p_ghost"), RuleViolation.UNKNOWN_POINT);
        game.move("r_mid");
        assertViolation(() -> game.investigate("p_mid"), RuleViolation.POINT_NOT_FOR_JOB); // p_mid는 b,c만
        assertThat(game.apOf("job_a")).isEqualTo(5); // 이동은 무료, 실패한 행동도 AP를 쓰지 않는다
    }

    @Test
    void 조사하면_단서를_얻고_다시_조사하면_새로운_것이_없다() {
        game.start();
        assertThat(game.pointStatus("job_a", "p_start")).isEqualTo(PointStatus.NOT_VISITED);

        ActionResult first = game.investigate("p_start");
        assertThat(first.newClueIds()).containsExactly("k1");
        assertThat(game.foundBy("job_a")).containsEntry("k1", 1);
        assertThat(game.pointStatus("job_a", "p_start")).isEqualTo(PointStatus.VISITED);

        ActionResult again = game.investigate("p_start");
        assertThat(again.newClueIds()).isEmpty();
        assertThat(again.text()).contains("새로 알아낸 것은 없다");
        assertThat(game.apOf("job_a")).isEqualTo(3);
    }

    @Test
    void 스스로_찾은_선행_단서는_같은_라운드에_이어진다() {
        game.start();
        game.endTurn(); // job_b 차례
        game.investigate("p_start");
        game.move("r_mid");
        assertThat(game.investigate("p_mid").newClueIds()).containsExactly("k2");
    }

    @Test
    void 다른_직업이_찾은_단서는_공유된_다음_라운드에_이어진다() {
        game.start();
        game.investigate("p_start");  // job_a: k1
        game.endTurn();
        game.endTurn();               // job_c 차례
        game.move("r_mid");
        game.move("r_end");
        assertThat(game.investigate("p_end").newClueIds()).isEmpty(); // k1을 모름
        finishInvestigation();
        reportAll(true);              // job_a가 k1 공유

        assertThat(game.round()).isEqualTo(2);
        assertThat(game.publicClueIds()).contains("k1");
        assertThat(game.knows("job_c", "k1")).isTrue();
        assertThat(game.pointStatus("job_c", "p_end")).isEqualTo(PointStatus.NEW_LEAD);

        game.endTurn();
        game.endTurn();               // job_c 차례
        game.move("r_mid");
        game.move("r_end");
        assertThat(game.investigate("p_end").newClueIds()).containsExactly("k3");
        assertThat(game.pointStatus("job_c", "p_end")).isEqualTo(PointStatus.VISITED);
    }

    @Test
    void 공유하지_않은_단서로는_다른_직업의_연계가_열리지_않는다() {
        game.start();
        game.investigate("p_start");  // job_a: k1
        finishInvestigation();
        reportAll(false);

        assertThat(game.knows("job_c", "k1")).isFalse();
        assertThat(game.knows("job_a", "k1")).isTrue();
        assertThat(game.reportCandidates("job_a")).containsExactly("k1"); // 다음 라운드에 공유 가능
    }

    @Test
    void 리포트는_찾았고_공개되지_않은_단서만_낼_수_있다() {
        game.start();
        game.investigate("p_start");  // job_a: k1
        finishInvestigation();

        assertThat(game.activeJobId()).isEqualTo("job_a");
        assertViolation(() -> game.submitReport(List.of("k2")), RuleViolation.CLUE_NOT_REPORTABLE);
        game.submitReport(List.of("k1"));
        assertThat(game.activeJobId()).isEqualTo("job_b");
        assertThat(game.publicClueIds()).isEmpty(); // 모두 제출할 때까지 공개되지 않는다

        reportAll(true);
        assertThat(game.reports()).hasSize(4);
        assertThat(game.reports().getFirst()).isEqualTo(new Report(1, "job_a", List.of("k1")));
        assertThat(game.publicClueIds()).containsExactly("k1");
        assertThat(game.reportCandidates("job_a")).isEmpty();
    }

    @Test
    void 차례는_맵의_직업_순서대로_돌고_마지막_뒤에_리포트() {
        game.start();
        assertThat(game.activeJobId()).isEqualTo("job_a");
        game.endTurn();
        assertThat(game.activeJobId()).isEqualTo("job_b");
        game.endTurn();
        game.endTurn();
        assertThat(game.activeJobId()).isEqualTo("job_d");
        game.endTurn();
        assertThat(game.phase()).isEqualTo(GamePhase.REPORT);
        assertThat(game.activeJobId()).isEqualTo("job_a");
    }

    @Test
    void 새_라운드마다_시작_방에서_AP를_채워_출발한다() {
        game.start();
        game.move("r_mid");
        skipRound();

        assertThat(game.round()).isEqualTo(2);
        assertThat(game.roomOf("job_a")).isEqualTo("r_start");
        assertThat(game.apOf("job_a")).isEqualTo(5);
    }

    @Test
    void 마지막_라운드_리포트_뒤에_최종_지목() {
        game.start();
        skipRound();
        skipRound();
        assertThat(game.round()).isEqualTo(3);
        skipRound();
        assertThat(game.phase()).isEqualTo(GamePhase.FINAL_VOTE);
        assertThat(game.activeJobId()).isNull();
    }

    @Test
    void 같은_방의_인물에게_직업의_질문을_한다() {
        game.start(); // job_a
        assertViolation(() -> game.talk("n_other"), RuleViolation.NPC_NOT_HERE);
        game.move("r_end");

        ActionResult first = game.talk("n_other");
        assertThat(first.text()).startsWith("다른 사람에게 물었다: \"A가 묻는 말\"");
        assertThat(first.newClueIds()).containsExactly("k4");
        assertThat(game.npcStatus("job_a", "n_other")).isEqualTo(PointStatus.VISITED);

        ActionResult second = game.talk("n_other"); // 단서는 다 얻었으니 A에게 하는 답변
        assertThat(second.newClueIds()).isEmpty();
        assertThat(second.text()).endsWith("다른 사람: \"다른 사람이 A에게 하는 말\"");

        ActionResult third = game.talk("n_other");
        assertThat(third.text()).endsWith("다른 사람은 같은 대답을 되풀이한다: \"다른 사람이 A에게 하는 말\"");
    }

    @Test
    void 직업마다_인물의_답변이_다르다() {
        game.start();
        game.endTurn(); // job_b: n_other 에게서 얻을 단서가 없다
        game.move("r_end");
        ActionResult talk = game.talk("n_other");
        assertThat(talk.text()).contains("B가 묻는 말", "다른 사람이 B에게 하는 말");
        assertThat(talk.text()).doesNotContain("A에게");
    }

    @Test
    void 답변_대사가_없으면_알리바이를_말한다() {
        var tree = Fixtures.tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(1).get("answers")).remove("job_b");
        game = new Game("g2", Fixtures.toCase(tree), Fixtures.tinyMap(), 5);
        game.start();
        game.endTurn(); // job_b
        game.move("r_end");
        assertThat(game.talk("n_other").text()).endsWith("다른 사람: \"다른 사람의 알리바이\"");
    }

    @Test
    void 본인_행동_기록은_다른_직업에게_보이지_않는다() {
        game.start();
        game.investigate("p_start");
        String privateText = game.logFor("job_a").getLast().text();

        assertThat(game.logFor("job_b")).extracting(LogEntry::text).doesNotContain(privateText);
        assertThat(game.logFor(null)).allMatch(e -> e.jobId() == null);
    }

    @Test
    void 범인을_맞히면_승리하고_동기_수법은_보너스() {
        game.start();
        skipRound();
        skipRound();
        skipRound();
        assertViolation(() -> game.accuse("n_ghost", "m_right", "x_right"), RuleViolation.UNKNOWN_NPC);
        assertViolation(() -> game.accuse("n_culprit", "m_ghost", "x_right"), RuleViolation.UNKNOWN_OPTION);

        AccusationResult result = game.accuse("n_culprit", "m_wrong", "x_right");

        assertThat(game.phase()).isEqualTo(GamePhase.REVEAL);
        assertThat(result.investigatorsWin()).isTrue();
        assertThat(result.motiveCorrect()).isFalse();
        assertThat(result.bonusCount()).isEqualTo(1);
        assertViolation(() -> game.accuse("n_culprit", "m_right", "x_right"), RuleViolation.WRONG_PHASE);
    }

    @Test
    void 엉뚱한_사람을_지목하면_패배() {
        game.start();
        skipRound();
        skipRound();
        skipRound();
        assertThat(game.accuse("n_other", "m_right", "x_right").investigatorsWin()).isFalse();
    }
}
