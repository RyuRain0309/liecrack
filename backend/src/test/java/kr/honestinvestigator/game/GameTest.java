package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Random;
import kr.honestinvestigator.scenario.Fixtures;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/**
 * 최소 사건(fixtures/tiny)으로 규칙을 확인한다.
 * <pre>
 * r_start(p_start[a,b]) - r_mid(p_mid[b,c], n_culprit) - r_end(p_end[c,d,a], n_other)
 * k1 @p_start [a,b]                  (거짓 버전 있음)
 * k2 @p_mid   [b,c] requires k1
 * k3 @p_end   [c,d] requires k1      (거짓 버전 있음)
 * k4 NPC n_other [a,d] (레드헤링)
 * 3라운드, 테스트에서는 AP 5
 * </pre>
 */
class GameTest {

    private static Game newGame(String player, String insider) {
        return newGame(Fixtures.tinyCaseTree(), player, insider);
    }

    private static Game newGame(ObjectNode caseTree, String player, String insider) {
        return new Game("g", Fixtures.toCase(caseTree), Fixtures.tinyMap(), 5, player, insider, new Random(7));
    }

    private static void assertViolation(ThrowingCallable call, RuleViolation violation) {
        assertThatThrownBy(call).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(violation));
    }

    /** 플레이어는 아무것도 공유하지 않고 라운드를 끝낸다. */
    private static void skipRound(Game game) {
        game.endTurn();
        game.submitReport(List.of());
        game.proceed();
    }

    private static SharedEntry entry(Game game, String jobId, String clueId) {
        return game.sharedEntries().stream()
                .filter(e -> e.jobId().equals(jobId) && e.clueId().equals(clueId))
                .findFirst().orElseThrow();
    }

    // --- 시작과 봇 ---

    @Test
    void 플레이어_직업과_내부자는_서로_달라야_한다() {
        assertThatThrownBy(() -> newGame("job_a", "job_a")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> newGame("job_x", "job_a")).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(RuleViolation.UNKNOWN_JOB));
    }

    @Test
    void 시작하면_봇이_먼저_조사하고_플레이어가_조사한다() {
        Game game = newGame("job_a", "job_d");
        game.start();

        assertThat(game.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(game.round()).isEqualTo(1);
        assertThat(game.apOf("job_a")).isEqualTo(5);
        assertThat(game.roomOf("job_a")).isEqualTo("r_start");
        assertThat(game.foundBy("job_b")).containsKeys("k1", "k2"); // 스스로 찾은 k1로 k2까지
        assertThat(game.foundBy("job_d")).containsKey("k4");
        assertThat(game.foundBy("job_c")).isEmpty();               // k2, k3 모두 k1을 알아야 한다
        assertThat(game.logFor("job_a")).noneMatch(e -> e.jobId() != null); // 봇의 행동은 보이지 않는다
    }

    @Test
    void 조사_단계가_아니면_행동할_수_없다() {
        Game game = newGame("job_a", "job_d");
        assertViolation(() -> game.move("r_mid"), RuleViolation.WRONG_PHASE);
        assertViolation(game::endTurn, RuleViolation.WRONG_PHASE);
        assertViolation(() -> game.submitReport(List.of()), RuleViolation.WRONG_PHASE);
        assertViolation(() -> game.challenge(1), RuleViolation.WRONG_PHASE);
        assertViolation(game::proceed, RuleViolation.WRONG_PHASE);
        assertViolation(() -> game.accuse("n_culprit", "m_right", "x_right", "job_d"), RuleViolation.WRONG_PHASE);
    }

    // --- 플레이어 행동 ---

    @Test
    void 어느_방이든_행동_없이_이동하고_지나간_경로가_기록된다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        assertViolation(() -> game.move("r_nowhere"), RuleViolation.UNKNOWN_ROOM);

        ActionResult r = game.move("r_end");

        assertThat(game.roomOf("job_a")).isEqualTo("r_end");
        assertThat(game.apOf("job_a")).isEqualTo(5);
        assertThat(r.text()).isEqualTo("시작 → 중간 → 끝으로 이동했다.");
        assertThat(game.move("r_end").text()).contains("이미");
    }

    @Test
    void AP는_조사와_대화에만_쓰고_다_쓰면_이동만_할_수_있다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        for (int i = 0; i < 5; i++) {
            game.investigate("p_start");
        }
        assertViolation(() -> game.investigate("p_start"), RuleViolation.NO_AP);
        game.move("r_mid");
        assertViolation(() -> game.talk("n_culprit"), RuleViolation.NO_AP);
    }

    @Test
    void 같은_방의_자기_직업_지점만_조사할_수_있다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        assertViolation(() -> game.investigate("p_mid"), RuleViolation.POINT_NOT_HERE);
        assertViolation(() -> game.investigate("p_ghost"), RuleViolation.UNKNOWN_POINT);
        game.move("r_mid");
        assertViolation(() -> game.investigate("p_mid"), RuleViolation.POINT_NOT_FOR_JOB);
        assertThat(game.apOf("job_a")).isEqualTo(5);
    }

    @Test
    void 조사하면_단서를_얻고_다시_조사하면_새로운_것이_없다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        assertThat(game.investigate("p_start").newClueIds()).containsExactly("k1");
        assertThat(game.pointStatus("job_a", "p_start")).isEqualTo(PointStatus.VISITED);
        assertThat(game.investigate("p_start").text()).contains("새로 알아낸 것은 없다");
    }

    @Test
    void 인물에게_직업의_질문을_하고_답변을_듣는다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        assertViolation(() -> game.talk("n_other"), RuleViolation.NPC_NOT_HERE);
        game.move("r_end");

        ActionResult first = game.talk("n_other");
        assertThat(first.text()).startsWith("다른 사람에게 물었다: \"A가 묻는 말\"");
        assertThat(first.newClueIds()).containsExactly("k4");
        assertThat(game.talk("n_other").text()).endsWith("다른 사람: \"다른 사람이 A에게 하는 말\"");
        assertThat(game.talk("n_other").text()).endsWith("다른 사람은 같은 대답을 되풀이한다: \"다른 사람이 A에게 하는 말\"");
    }

    @Test
    void 직업마다_인물의_답변이_다르고_없으면_알리바이를_말한다() {
        Game game = newGame("job_b", "job_d");
        game.start();
        game.move("r_end");
        assertThat(game.talk("n_other").text()).contains("B가 묻는 말", "다른 사람이 B에게 하는 말");

        ObjectNode tree = Fixtures.tinyCaseTree();
        ((ObjectNode) tree.get("suspects").get(1).get("answers")).remove("job_b");
        Game noAnswer = newGame(tree, "job_b", "job_d");
        noAnswer.start();
        noAnswer.move("r_end");
        assertThat(noAnswer.talk("n_other").text()).endsWith("다른 사람: \"다른 사람의 알리바이\"");
    }

    // --- 리포트와 회의 ---

    @Test
    void 리포트를_내면_봇_리포트와_함께_공개되고_회의가_열린다() {
        Game game = newGame("job_a", "job_d");
        game.start();
        game.investigate("p_start"); // k1
        game.endTurn();
        assertThat(game.phase()).isEqualTo(GamePhase.REPORT);
        assertViolation(() -> game.submitReport(List.of("k2")), RuleViolation.CLUE_NOT_REPORTABLE);

        game.submitReport(List.of("k1"));

        assertThat(game.phase()).isEqualTo(GamePhase.MEETING);
        assertThat(entry(game, "job_a", "k1").falseVersion()).isFalse();
        assertThat(entry(game, "job_b", "k2").falseVersion()).isFalse();
        assertThat(game.publicClueIds()).contains("k1", "k2", "k4");
        assertThat(game.reportCandidates("job_a")).isEmpty();
        assertThat(game.challengesLeft()).isEqualTo(Game.CHALLENGES_PER_GAME);
    }

    @Test
    void 정직한_봇은_진짜만_내부자는_라운드당_최대_하나를_거짓으로_공유한다() {
        for (String insider : List.of("job_b", "job_c", "job_d")) {
            for (int seed = 1; seed <= 5; seed++) {
                Game game = new Game("g", Fixtures.toCase(Fixtures.tinyCaseTree()), Fixtures.tinyMap(), 5,
                        "job_a", insider, new Random(seed));
                game.start();
                for (int round = 1; round <= 3; round++) {
                    skipRound(game);
                }
                var lies = game.sharedEntries().stream().filter(SharedEntry::falseVersion).toList();
                assertThat(lies).allMatch(e -> e.jobId().equals(insider));
                assertThat(lies).allMatch(e -> e.clueId().equals("k1") || e.clueId().equals("k3"));
                for (int round = 1; round <= 3; round++) {
                    int r = round;
                    assertThat(lies.stream().filter(e -> e.round() == r).count()).isLessThanOrEqualTo(1);
                }
            }
        }
    }

    /** k1을 job_b만 볼 수 있게 바꾼다: 내부자 job_b가 k1을 거짓으로 공유하면 아무도 k1의 진실을 모른다. */
    private static Game liarHoldsKey() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        Fixtures.clue(tree, "k1").set("revealedTo", Fixtures.strings("job_b"));
        return newGame(tree, "job_c", "job_b");
    }

    @Test
    void 거짓_공유로는_연계가_열리지_않고_이의_제기로_밝혀지면_열린다() {
        Game game = liarHoldsKey();
        game.start();
        game.endTurn();
        game.submitReport(List.of());

        SharedEntry lie = entry(game, "job_b", "k1");
        assertThat(lie.falseVersion()).isTrue();
        assertThat(game.knows("job_c", "k1")).isFalse();

        ChallengeResult r = game.challenge(lie.entryId());

        assertThat(r.wasFalse()).isTrue();
        assertThat(r.text()).contains("거짓이었다", "단서 k1 본문");
        assertThat(entry(game, "job_b", "k1").state()).isEqualTo(ChallengeState.EXPOSED);
        assertThat(game.knows("job_c", "k1")).isTrue();
        assertThat(game.challengesLeft()).isEqualTo(1);

        game.proceed();
        game.move("r_end");
        assertThat(game.investigate("p_end").newClueIds()).containsExactly("k3"); // k1 진실로 열림
    }

    @Test
    void 진짜_보고에_이의를_걸면_사실로_확인되고_기회만_쓴다() {
        Game game = liarHoldsKey();
        game.start();
        game.endTurn();
        game.submitReport(List.of());
        SharedEntry truth = entry(game, "job_b", "k2");

        ChallengeResult r = game.challenge(truth.entryId());

        assertThat(r.wasFalse()).isFalse();
        assertThat(r.text()).contains("사실로 확인됐다");
        assertThat(entry(game, "job_b", "k2").state()).isEqualTo(ChallengeState.CONFIRMED);
        assertThat(game.challengesLeft()).isEqualTo(1);
    }

    @Test
    void 이의_제기는_다른_직업의_판정_전_항목에만_게임당_2번() {
        Game game = newGame("job_a", "job_d");
        game.start();
        game.investigate("p_start");
        game.endTurn();
        game.submitReport(List.of("k1"));
        int mine = entry(game, "job_a", "k1").entryId();
        int b1 = entry(game, "job_b", "k1").entryId();
        int b2 = entry(game, "job_b", "k2").entryId();
        int d4 = entry(game, "job_d", "k4").entryId();

        assertViolation(() -> game.challenge(mine), RuleViolation.NOT_CHALLENGEABLE);
        assertViolation(() -> game.challenge(999), RuleViolation.UNKNOWN_ENTRY);
        game.challenge(b1);
        assertViolation(() -> game.challenge(b1), RuleViolation.NOT_CHALLENGEABLE);
        game.challenge(b2);
        assertViolation(() -> game.challenge(d4), RuleViolation.NO_CHALLENGES_LEFT);
        assertThat(game.isChallengeable(d4)).isFalse();
    }

    @Test
    void 회의를_마치면_다음_라운드가_시작되고_마지막_뒤에는_최종_지목() {
        Game game = newGame("job_a", "job_d");
        game.start();
        game.move("r_mid");
        skipRound(game);
        assertThat(game.round()).isEqualTo(2);
        assertThat(game.roomOf("job_a")).isEqualTo("r_start");
        assertThat(game.apOf("job_a")).isEqualTo(5);
        skipRound(game);
        game.endTurn();
        game.submitReport(List.of());
        game.proceed();
        assertThat(game.phase()).isEqualTo(GamePhase.FINAL_VOTE);
    }

    // --- 최종 지목 ---

    private static Game atFinalVote() {
        Game game = newGame("job_a", "job_d");
        game.start();
        for (int i = 0; i < 3; i++) {
            skipRound(game);
        }
        return game;
    }

    @Test
    void 범인을_맞히면_승리하고_동기_수법_내부자는_보너스() {
        Game game = atFinalVote();
        assertViolation(() -> game.accuse("n_ghost", "m_right", "x_right", "job_d"), RuleViolation.UNKNOWN_NPC);
        assertViolation(() -> game.accuse("n_culprit", "m_ghost", "x_right", "job_d"), RuleViolation.UNKNOWN_OPTION);
        assertViolation(() -> game.accuse("n_culprit", "m_right", "x_right", "job_a"), RuleViolation.UNKNOWN_OPTION);

        AccusationResult result = game.accuse("n_culprit", "m_wrong", "x_right", "job_d");

        assertThat(game.phase()).isEqualTo(GamePhase.REVEAL);
        assertThat(result.investigatorsWin()).isTrue();
        assertThat(result.insiderCorrect()).isTrue();
        assertThat(result.bonusCount()).isEqualTo(2);
    }

    @Test
    void 엉뚱한_사람을_지목하면_패배() {
        Game game = atFinalVote();
        AccusationResult result = game.accuse("n_other", "m_right", "x_right", "job_b");
        assertThat(result.investigatorsWin()).isFalse();
        assertThat(result.insiderCorrect()).isFalse();
    }
}
