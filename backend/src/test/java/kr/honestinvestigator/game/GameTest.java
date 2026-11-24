package kr.honestinvestigator.game;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.strings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import kr.honestinvestigator.scenario.Fixtures;
import kr.honestinvestigator.scenario.model.ProofSlot;
import kr.honestinvestigator.scenario.model.Topic;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/**
 * fixtures/tiny로 엔진 규칙을 확인한다.
 * <pre>
 * r_start(p_start: k_body, 수사관 i_doc) - r_mid(p_mid: k_trace←k_cause, 범인) - r_end(p_end: k_motive, 다른 사람)
 * i_doc 감정(k_body) → k_cause,  i_doc about k_trace → k_doc_note
 * 범인 ALIBI → k_alibi,  다른 사람 ALIBI → k_other
 * x_alibi: k_alibi ← k_trace | k_doc_note → k_confess
 * 입증: 기회 k_confess|k_trace, 수단 k_cause, 동기 k_motive
 * </pre>
 */
class GameTest {

    private static Game newGame() {
        return newGame(Fixtures.tinyCaseTree());
    }

    private static Game newGame(ObjectNode caseTree) {
        Game g = new Game("g1", Fixtures.toCase(caseTree), Fixtures.tinyMap());
        g.start();
        return g;
    }

    /** 모든 단서를 모은 상태(모순은 아직 안 깸). */
    private static Game collected() {
        Game g = newGame();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.investigate("p_end");
        g.ask("n_culprit", Topic.ALIBI);
        g.ask("n_other", Topic.ALIBI);
        g.askAbout("i_doc", "k_trace");
        return g;
    }

    private static void assertRule(ThrowingCallable call, RuleViolation violation) {
        assertThatThrownBy(call).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(violation));
    }

    private static Map<ProofSlot, String> proof(String opportunity, String means, String motive) {
        Map<ProofSlot, String> m = new EnumMap<>(ProofSlot.class);
        m.put(ProofSlot.OPPORTUNITY, opportunity);
        m.put(ProofSlot.MEANS, means);
        m.put(ProofSlot.MOTIVE, motive);
        return m;
    }

    private static Line lastLine(Game g, String npcId) {
        return g.conversation(npcId).getLast();
    }

    // --- 단계 ---

    @Test
    void 시작하면_조사_단계이고_신뢰도는_가득이다() {
        Game g = newGame();
        assertThat(g.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(g.roomId()).isEqualTo("r_start");
        assertThat(g.notebook()).isEmpty();
    }

    @Test
    void 시작_전에는_조사할_수_없다() {
        Game g = new Game("g", Fixtures.tinyCase(), Fixtures.tinyMap());
        assertRule(() -> g.investigate("p_start"), RuleViolation.WRONG_PHASE);
    }

    // --- 탐색 ---

    @Test
    void 이동은_무료이고_경로가_기록된다() {
        Game g = newGame();
        g.move("r_end");
        assertThat(g.roomId()).isEqualTo("r_end");
        assertThat(g.log().getLast().text()).isEqualTo("시작 → 중간 → 끝으로 이동했다.");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertRule(() -> g.move("r_nowhere"), RuleViolation.UNKNOWN_ROOM);
    }

    @Test
    void 조사하면_그_방으로_걸어가서_단서를_얻는다() {
        Game g = newGame();
        assertThat(g.investigate("p_end")).containsExactly("k_motive");
        assertThat(g.roomId()).isEqualTo("r_end");
        assertThat(g.notebook()).containsExactly("k_motive");
        assertThat(g.investigate("p_end")).isEmpty();
        assertThat(g.log().getLast().text()).contains("더 찾을 것이 없다");
    }

    @Test
    void 선행_단서를_얻으면_다시_볼_것이_생긴다() {
        Game g = newGame();
        assertThat(g.investigate("p_mid")).isEmpty();
        assertThat(g.log().getLast().text()).contains("중간 지점 묘사");
        assertThat(g.pointProgress("p_mid")).isEqualTo(Game.Progress.DONE);

        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        assertThat(g.pointProgress("p_mid")).isEqualTo(Game.Progress.NEW_LEAD);
        assertThat(g.investigate("p_mid")).containsExactly("k_trace");
        assertThat(g.pointProgress("p_mid")).isEqualTo(Game.Progress.DONE);
        assertThat(g.pointProgress("p_end")).isEqualTo(Game.Progress.NOT_YET);
    }

    // --- 대화 ---

    @Test
    void 주제를_물으면_증언을_얻고_다시_물으면_되풀이한다() {
        Game g = newGame();
        assertThat(g.ask("n_culprit", Topic.ALIBI)).containsExactly("k_alibi");
        assertThat(g.roomId()).isEqualTo("r_mid");
        List<Line> talk = g.conversation("n_culprit");
        assertThat(talk.get(0).detective()).isTrue();
        assertThat(talk.get(0).text()).isEqualTo(Topic.ALIBI.question());
        assertThat(talk.get(1).text()).isEqualTo("단서 k_alibi 본문");
        assertThat(talk.get(1).revealed()).containsExactly("k_alibi");

        assertThat(g.ask("n_culprit", Topic.ALIBI)).isEmpty();
        assertThat(lastLine(g, "n_culprit").text()).isEqualTo("단서 k_alibi 본문");
        assertThat(lastLine(g, "n_culprit").revealed()).isEmpty();
    }

    @Test
    void 할_말이_없는_주제에는_회피한다() {
        Game g = newGame();
        assertThat(g.ask("n_culprit", Topic.VICTIM)).isEmpty();
        assertThat(lastLine(g, "n_culprit").text()).isEqualTo("범인의 회피 대사");
        assertRule(() -> g.ask("n_ghost", Topic.ALIBI), RuleViolation.UNKNOWN_NPC);
    }

    @Test
    void 물었던_주제에_새_증언이_생기면_표시된다() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        clue(tree, "k_other").set("requires", strings("k_body"));
        Game g = newGame(tree);
        assertThat(g.topicProgress("n_other", Topic.ALIBI)).isEqualTo(Game.Progress.NOT_YET);
        g.ask("n_other", Topic.ALIBI);
        assertThat(lastLine(g, "n_other").text()).isEqualTo("다른 사람의 회피 대사");
        assertThat(g.topicProgress("n_other", Topic.ALIBI)).isEqualTo(Game.Progress.DONE);
        g.investigate("p_start");
        assertThat(g.topicProgress("n_other", Topic.ALIBI)).isEqualTo(Game.Progress.NEW_LEAD);
    }

    @Test
    void 수첩의_단서를_보여_주며_물을_수_있다() {
        Game g = newGame();
        assertRule(() -> g.askAbout("i_doc", "k_trace"), RuleViolation.CLUE_NOT_IN_NOTEBOOK);
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        assertThat(g.askAbout("i_doc", "k_trace")).containsExactly("k_doc_note");
        assertThat(g.askAbout("n_culprit", "k_trace")).isEmpty();
        assertThat(lastLine(g, "n_culprit").text()).isEqualTo("범인의 회피 대사");
    }

    @Test
    void 용의자와_승무원에게_묻는_주제가_다르다() {
        Game g = newGame();
        assertRule(() -> g.ask("i_doc", Topic.ALIBI), RuleViolation.WRONG_TOPIC);
        assertRule(() -> g.ask("n_culprit", Topic.DUTY), RuleViolation.WRONG_TOPIC);
        g.ask("i_doc", Topic.DUTY);
        assertThat(lastLine(g, "i_doc").text()).isEqualTo("의사의 회피 대사");
    }

    // --- 조언 ---

    @Test
    void 조언은_현장부터_시작해_다음에_볼_방향을_짚는다() {
        Game g = newGame();
        assertThat(g.advise("i_doc")).contains("현장", "시작의 시작 지점이요");

        g.investigate("p_start");
        assertThat(g.advise("i_doc")).contains("저한테 보여 주실", "제 분야는 시신 감정이에요");

        g.analyze("i_doc", "k_body");
        // 사인을 알게 되어 열린 중간 방(흔적)을, 아직 안 본 끝 방보다 먼저 짚는다
        assertThat(g.advise("i_doc")).contains("방금 알게 된 것과 이어지는", "중간 쪽");
        assertThat(lastLine(g, "i_doc").detective()).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 깰_수_있는_모순이_있으면_그_용의자를_짚고_다_모으면_지목을_권한다() {
        Game g = collected();
        assertThat(g.advise("i_doc")).contains("범인 씨가 한 말 중에");
        g.contradict("k_alibi", "k_trace");
        assertThat(g.advise("i_doc")).contains("범인을 지목해 볼 만해요");
    }

    @Test
    void 조언은_정답을_말하지_않는다() {
        Game g = collected();
        String hint = g.advise("i_doc");
        assertThat(hint).doesNotContain("단서 k_", "흔적", "의사 소견", "범인 알리바이");
        assertRule(() -> g.advise("n_culprit"), RuleViolation.NOT_AN_INVESTIGATOR);
    }

    // --- 감정 ---

    @Test
    void 수사관에게_감정을_맡기면_새_단서가_나온다() {
        Game g = newGame();
        g.investigate("p_start");
        assertThat(g.analyze("i_doc", "k_body")).containsExactly("k_cause");
        assertThat(g.roomId()).isEqualTo("r_start");
        assertThat(g.analyze("i_doc", "k_body")).isEmpty();
        assertThat(lastLine(g, "i_doc").text()).isEqualTo("단서 k_cause 본문");
    }

    @Test
    void 분야가_아닌_감정은_거절하지만_벌점은_없다() {
        Game g = newGame();
        g.investigate("p_end");
        assertThat(g.analyze("i_doc", "k_motive")).isEmpty();
        assertThat(lastLine(g, "i_doc").text()).contains("제 분야는 시신 감정");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 용의자에게는_감정을_맡길_수_없다() {
        Game g = newGame();
        g.investigate("p_start");
        assertRule(() -> g.analyze("n_culprit", "k_body"), RuleViolation.NOT_AN_INVESTIGATOR);
    }

    // --- 모순 지적 ---

    @Test
    void 맞는_증거를_내밀면_증언이_깨지고_자백이_나온다() {
        Game g = collected();
        assertThat(g.isBroken("k_alibi")).isFalse();
        assertThat(g.contradict("k_alibi", "k_doc_note")).isTrue();
        assertThat(g.isBroken("k_alibi")).isTrue();
        assertThat(g.notebook()).contains("k_confess");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        List<Line> talk = g.conversation("n_culprit");
        assertThat(talk.get(talk.size() - 2).text()).isEqualTo("범인의 반응 대사");
        assertThat(talk.get(talk.size() - 2).mark()).isEqualTo(Line.Mark.BROKEN);
        assertThat(talk.getLast().revealed()).containsExactly("k_confess");
        assertRule(() -> g.contradict("k_alibi", "k_trace"), RuleViolation.ALREADY_BROKEN);
    }

    @Test
    void 헛짚으면_신뢰도가_깎이고_같은_조합은_다시_받지_않는다() {
        Game g = collected();
        assertThat(g.contradict("k_alibi", "k_motive")).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(lastLine(g, "n_culprit").text()).isEqualTo("범인의 반박 대사");
        assertThat(lastLine(g, "n_culprit").mark()).isEqualTo(Line.Mark.MISS);
        assertThat(g.missedEvidence("k_alibi")).containsExactly("k_motive");

        assertRule(() -> g.contradict("k_alibi", "k_motive"), RuleViolation.ALREADY_TRIED);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
    }

    @Test
    void 참인_증언을_몰아붙여도_헛짚은_것이다() {
        Game g = collected();
        assertThat(g.contradict("k_other", "k_trace")).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
    }

    @Test
    void 용의자의_증언이_아니면_지적할_수_없다() {
        Game g = collected();
        assertRule(() -> g.contradict("k_doc_note", "k_trace"), RuleViolation.NOT_A_STATEMENT);
        assertRule(() -> g.contradict("k_body", "k_trace"), RuleViolation.NOT_A_STATEMENT);
        assertRule(() -> g.contradict("k_alibi", "k_alibi"), RuleViolation.SAME_CLUE);
        assertRule(() -> g.contradict("k_alibi", "k_confess"), RuleViolation.CLUE_NOT_IN_NOTEBOOK);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 신뢰도를_모두_잃으면_실패로_끝난다() {
        Game g = collected();
        for (String wrong : List.of("k_body", "k_cause", "k_motive", "k_alibi", "k_trace")) {
            g.contradict("k_other", wrong);
        }
        assertThat(g.credibility()).isZero();
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
        assertThat(g.verdict().ending()).isEqualTo(Verdict.Ending.CREDIBILITY_LOST);
        assertRule(() -> g.investigate("p_start"), RuleViolation.WRONG_PHASE);
    }

    @Test
    void 함정_용의자의_거짓말을_깨면_혐의가_풀린다() {
        ObjectNode tree = Fixtures.tinyCaseTree();
        ObjectNode x = ((tools.jackson.databind.node.ArrayNode) tree.get("contradictions")).addObject();
        x.put("contradictionId", "x_other").put("statementId", "k_other").put("reaction", "다른 사람의 반응")
                .put("clears", true);
        x.set("evidence", strings("k_motive"));
        Game g = newGame(tree);
        g.investigate("p_end");
        g.ask("n_other", Topic.ALIBI);
        assertThat(g.isCleared("n_other")).isFalse();
        g.contradict("k_other", "k_motive");
        assertThat(g.isCleared("n_other")).isTrue();
        assertThat(g.isCleared("n_culprit")).isFalse();
        assertThat(g.log().getLast().text()).isEqualTo("다른 사람의 혐의가 풀렸다.");
    }

    // --- 최종 추궁 ---

    @Test
    void 범인과_세_칸을_모두_맞히면_해결() {
        Game g = collected();
        g.beginAccusation();
        assertThat(g.phase()).isEqualTo(GamePhase.ACCUSE);
        Verdict v = g.accuse("n_culprit", proof("k_trace", "k_cause", "k_motive")).orElseThrow();
        assertThat(v.solved()).isTrue();
        assertThat(v.accusationAttempts()).isEqualTo(1);
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
    }

    @Test
    void 범인을_잘못_지목하면_실패로_끝난다() {
        Game g = collected();
        g.beginAccusation();
        Verdict v = g.accuse("n_other", proof("k_trace", "k_cause", "k_motive")).orElseThrow();
        assertThat(v.ending()).isEqualTo(Verdict.Ending.WRONG_CULPRIT);
        assertThat(v.accusedNpcId()).isEqualTo("n_other");
    }

    @Test
    void 칸이_틀리면_어느_칸인지_알려_주고_다시_낼_수_있다() {
        Game g = collected();
        g.beginAccusation();
        assertThat(g.accuse("n_culprit", proof("k_trace", "k_body", "k_motive"))).isEmpty();
        assertThat(g.lastWrongSlots()).containsExactly(ProofSlot.MEANS);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(g.phase()).isEqualTo(GamePhase.ACCUSE);

        g.cancelAccusation();
        g.contradict("k_alibi", "k_trace");
        g.beginAccusation();
        assertThat(g.lastWrongSlots()).isEmpty();
        Verdict v = g.accuse("n_culprit", proof("k_confess", "k_cause", "k_motive")).orElseThrow();
        assertThat(v.solved()).isTrue();
        assertThat(v.accusationAttempts()).isEqualTo(2);
    }

    @Test
    void 추궁은_용의자와_수첩의_단서로만_한다() {
        Game g = collected();
        g.beginAccusation();
        assertRule(() -> g.accuse("i_doc", proof("k_trace", "k_cause", "k_motive")), RuleViolation.NOT_A_SUSPECT);
        Map<ProofSlot, String> missing = proof("k_trace", "k_cause", null);
        assertRule(() -> g.accuse("n_culprit", missing), RuleViolation.INCOMPLETE_ACCUSATION);
        assertRule(() -> g.accuse("n_culprit", proof("k_confess", "k_cause", "k_motive")),
                RuleViolation.CLUE_NOT_IN_NOTEBOOK);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertRule(() -> g.investigate("p_start"), RuleViolation.WRONG_PHASE);
    }
}
