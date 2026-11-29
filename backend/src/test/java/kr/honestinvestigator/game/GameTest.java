package kr.honestinvestigator.game;

import static kr.honestinvestigator.scenario.Fixtures.clue;
import static kr.honestinvestigator.scenario.Fixtures.strings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.honestinvestigator.ai.VoiceReply;
import kr.honestinvestigator.ai.VoiceRequest;
import kr.honestinvestigator.scenario.Fixtures;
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
    void 시신이_있는_자리는_피해자_이름으로_부른다() {
        Game g = newGame();
        g.investigate("p_start");
        assertThat(g.finding().text()).startsWith("피해자의 시신 조사:");
    }

    @Test
    void 조사_결과는_가장_최근_것만_번호와_함께_남는다() {
        Game g = newGame();
        assertThat(g.finding()).isNull();
        g.investigate("p_end");
        assertThat(g.finding()).isEqualTo(new Game.Finding(1, "p_end", g.finding().text(), List.of("k_motive")));
        g.move("r_start");
        g.investigate("p_end");
        assertThat(g.finding().seq()).isEqualTo(2);
        assertThat(g.finding().clueIds()).isEmpty();
    }

    @Test
    void 시작_전에는_조사할_수_없다() {
        Game g = new Game("g", Fixtures.tinyCase(), Fixtures.tinyMap());
        assertRule(() -> g.investigate("p_start"), RuleViolation.WRONG_PHASE);
    }

    // --- 탐색 ---

    @Test
    void 이동은_무료이고_따로_남기지_않는다() {
        Game g = newGame();
        g.move("r_end");
        assertThat(g.roomId()).isEqualTo("r_end");
        assertThat(g.finding()).isNull();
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
        assertThat(g.finding().text()).contains("이미 조사했다").contains("더 얻을 정보가 없다");
    }

    @Test
    void 선행_단서를_얻으면_다시_볼_것이_생긴다() {
        Game g = newGame();
        assertThat(g.investigate("p_mid")).isEmpty();
        // 처음엔 무엇인지 모르는 흔적만 보인다
        assertThat(g.finding().text()).contains("중간 지점 묘사").contains("흐릿한 자국이 있다")
                .doesNotContain("k_trace 본문").doesNotContain("사인을 알고");
        assertThat(g.pointProgress("p_mid")).isEqualTo(Game.Progress.DONE);
        g.investigate("p_mid");
        assertThat(g.finding().text()).contains("흐릿한 자국이 있다").contains("그 이상 알 수 없다");

        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        assertThat(g.pointProgress("p_mid")).isEqualTo(Game.Progress.NEW_LEAD);
        assertThat(g.investigate("p_mid")).containsExactly("k_trace");
        // 다시 조사하면 발견 장면과 함께 얻는다. 얻은 뒤에는 모호한 문장이 사라진다
        assertThat(g.finding().text()).contains("다시 조사").contains("사인을 알고 다시 보니")
                .contains("k_trace 본문").doesNotContain("흐릿한 자국");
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
    void 단서가_없는_주제에는_정해_둔_대답을_하고_그것도_없으면_회피한다() {
        Game g = newGame();
        assertThat(g.ask("n_culprit", Topic.VICTIM)).isEmpty();
        assertThat(lastLine(g, "n_culprit").text()).isEqualTo("범인의 관계 대답");
        assertThat(g.notebook()).isEmpty();
        assertRule(() -> g.ask("n_ghost", Topic.ALIBI), RuleViolation.UNKNOWN_NPC);

        ObjectNode tree = Fixtures.tinyCaseTree();
        tree.remove("replies");
        Game bare = newGame(tree);
        bare.ask("n_culprit", Topic.VICTIM);
        assertThat(lastLine(bare, "n_culprit").text()).isEqualTo("범인의 회피 대사");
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
        assertThat(lastLine(g, "i_doc").text()).isEqualTo("의사의 근무 대답");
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
    }

    // --- 최종 추궁(최후의 반론) ---

    @Test
    void 범인을_지목하면_반론이_차례로_나오고_다_깨면_해결() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        assertThat(g.phase()).isEqualTo(GamePhase.CONFRONT);
        assertThat(g.confrontLines().getLast())
                .isEqualTo(new ConfrontLine("n_culprit", "범인의 기회 반론", Line.Mark.NONE, true));

        assertThat(g.rebut("k_trace")).isEmpty();
        assertThat(g.rebuttalIndex()).isEqualTo(1);
        List<ConfrontLine> lines = g.confrontLines();
        assertThat(lines.get(lines.size() - 2).mark()).isEqualTo(Line.Mark.BROKEN);
        assertThat(lines.getLast().text()).isEqualTo("범인의 수단 반론");

        g.rebut("k_cause");
        Verdict v = g.rebut("k_motive").orElseThrow();
        assertThat(v.solved()).isTrue();
        assertThat(v.presentations()).isEqualTo(3);
        assertThat(g.confrontLines().getLast().text()).isEqualTo("범인의 최종 자백");
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
    }

    @Test
    void 증거를_내밀며_한_말은_탐정의_대사로만_남고_판정은_증거로_한다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        // 말이 그럴듯해도 증거가 틀리면 헛짚은 것이다
        Game.ConfrontTurn miss = g.present("k_motive", "  당신이 흔적을 남겼소  ");
        assertThat(miss.lines()).extracting(ConfrontLine::text).containsExactly("당신이 흔적을 남겼소 (동기)", "범인의 반박 대사");
        assertThat(miss.claim()).isEqualTo("범인의 기회 반론");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);

        Game.ConfrontTurn hit = g.present("k_trace", null);
        assertThat(hit.lines()).containsExactly(
                new ConfrontLine(null, "이걸 보십시오. (흔적)", Line.Mark.NONE, false),
                new ConfrontLine("n_culprit", "기회 반론이 깨진 대사", Line.Mark.BROKEN, false),
                new ConfrontLine("n_culprit", "범인의 수단 반론", Line.Mark.NONE, true));
    }

    @Test
    void 대결_중_증거_없이_한_말은_판정_없이_남고_AI_횟수에_들어간다() {
        ChatLimits limits = new ChatLimits(200, 300, 12);
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_other");
        VoiceRequest r = g.prepareConfrontTalk("솔직히 말하시오", limits);
        assertThat(r.accused()).isTrue();
        assertThat(r.voiceOnly()).isFalse();
        assertThat(r.revealable()).isEmpty();
        assertThat(r.accusation()).isEqualTo(new VoiceRequest.Accusation("다른 사람의 반론", null));

        g.applyConfrontTalk("n_other", "솔직히 말하시오", new VoiceReply("저는 아무 짓도 안 했어요.", List.of("k_motive")));
        assertThat(g.confrontLines()).extracting(ConfrontLine::text)
                .containsExactly("다른 사람의 반론", "솔직히 말하시오", "저는 아무 짓도 안 했어요.");
        assertThat(g.confrontLines().getLast().claim()).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(g.chatCalls()).isEqualTo(1);
        assertThat(g.currentClaim()).isEqualTo("다른 사람의 반론");
        assertRule(() -> g.prepareConfrontTalk(" ", limits), RuleViolation.BAD_MESSAGE);
        assertRule(() -> g.applyConfrontTalk("n_culprit", "누구죠", new VoiceReply("-", List.of())),
                RuleViolation.WRONG_PHASE);
    }

    @Test
    void 범인이_아닌_사람을_지목해도_대결이_시작되고_어떤_증거로도_깨지지_않는다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_other");
        assertThat(g.phase()).isEqualTo(GamePhase.CONFRONT);
        assertThat(g.currentClaim()).isEqualTo("다른 사람의 반론");
        assertThat(g.confrontLines().getLast())
                .isEqualTo(new ConfrontLine("n_other", "다른 사람의 반론", Line.Mark.NONE, true));

        // 범인의 첫 반론을 깨는 증거도 소용없다. 범인에게 틀린 증거를 낸 것과 똑같이 신뢰도가 깎인다
        assertThat(g.rebut("k_trace")).isEmpty();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(g.confrontLines().getLast())
                .isEqualTo(new ConfrontLine("n_other", "다른 사람의 반박 대사", Line.Mark.MISS, false));
        assertThat(g.stageIndex()).isZero();
        assertThat(g.rebuttalIndex()).isEqualTo(-1);
        assertThat(g.missedRebuttalEvidence()).containsExactly("k_trace");
        assertRule(() -> g.rebut("k_trace"), RuleViolation.ALREADY_TRIED);
    }

    @Test
    void 범인이_아닌_사람과_맞서다_신뢰도를_모두_잃으면_엉뚱한_사람을_지목한_것으로_끝난다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_other");
        for (String evidence : List.of("k_trace", "k_cause", "k_motive", "k_body")) {
            assertThat(g.rebut(evidence)).isEmpty();
        }
        Verdict v = g.rebut("k_alibi").orElseThrow();
        assertThat(v.ending()).isEqualTo(Verdict.Ending.WRONG_CULPRIT);
        assertThat(v.accusedNpcId()).isEqualTo("n_other");
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
    }

    @Test
    void 범인이_아닌_사람에게서_마지막_신뢰도로_물러나도_엉뚱한_사람을_지목한_것으로_끝난다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_other");
        for (String evidence : List.of("k_trace", "k_cause", "k_motive", "k_body")) {
            g.rebut(evidence);
        }
        assertThat(g.credibility()).isEqualTo(1);
        assertThat(g.retreat().orElseThrow().ending()).isEqualTo(Verdict.Ending.WRONG_CULPRIT);
    }

    @Test
    void 범인이_아닌_사람에게서_물러나면_다시_골라_범인을_지목할_수_있다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_other");
        g.rebut("k_trace");
        assertThat(g.retreat()).isEmpty();
        assertThat(g.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 2);
        assertThat(g.confrontPaused()).isTrue();

        g.beginAccusation();
        assertThat(g.phase()).isEqualTo(GamePhase.ACCUSE);
        assertThat(g.confrontPaused()).isTrue();
        g.accuse("n_culprit");
        assertThat(g.confrontPaused()).isFalse();
        assertThat(g.currentClaim()).isEqualTo("범인의 기회 반론");
        // 앞선 대결의 말도 이어 남는다
        assertThat(g.confrontLines()).extracting(ConfrontLine::npcId).contains("n_other", "n_culprit");
        // 다른 사람에게 헛짚은 증거라도 범인의 반론에는 낼 수 있다
        assertThat(g.missedRebuttalEvidence()).isEmpty();
        g.rebut("k_trace");
        g.rebut("k_cause");
        assertThat(g.rebut("k_motive").orElseThrow().solved()).isTrue();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 2);
    }

    @Test
    void 반론에_엉뚱한_증거를_내밀면_신뢰도가_깎이고_같은_증거는_다시_받지_않는다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        assertThat(g.rebut("k_motive")).isEmpty();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(g.rebuttalIndex()).isZero();
        assertThat(g.confrontLines().getLast())
                .isEqualTo(new ConfrontLine("n_culprit", "범인의 반박 대사", Line.Mark.MISS, false));
        assertThat(g.missedRebuttalEvidence()).containsExactly("k_motive");
        assertRule(() -> g.rebut("k_motive"), RuleViolation.ALREADY_TRIED);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
    }

    @Test
    void 대결_중_신뢰도를_모두_잃으면_실패() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        for (String wrong : List.of("k_motive", "k_body", "k_cause", "k_alibi", "k_other")) {
            g.rebut(wrong);
        }
        assertThat(g.verdict().ending()).isEqualTo(Verdict.Ending.CREDIBILITY_LOST);
    }

    @Test
    void 대결에서_물러나면_신뢰도를_내고_조사로_돌아가며_범인을_다시_지목하면_남은_반론부터() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        g.rebut("k_trace");
        assertThat(g.retreat()).isEmpty();
        assertThat(g.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(g.confrontPaused()).isTrue();
        g.investigate("p_start");

        // 누구를 지목할지 처음부터 다시 고른다. 범인을 다시 지목하면 깨지 않은 반론부터 다시 듣는다
        g.beginAccusation();
        assertThat(g.phase()).isEqualTo(GamePhase.ACCUSE);
        g.accuse("n_culprit");
        assertThat(g.confrontPaused()).isFalse();
        assertThat(g.rebuttalIndex()).isEqualTo(1);
        assertThat(g.confrontLines().getLast().text()).isEqualTo("범인의 수단 반론");
        g.rebut("k_cause");
        Verdict v = g.rebut("k_motive").orElseThrow();
        assertThat(v.solved()).isTrue();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
    }

    @Test
    void 물러날_때_헛짚은_증거는_그대로_남는다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        g.rebut("k_motive");
        g.retreat();
        g.beginAccusation();
        g.accuse("n_culprit");
        assertThat(g.missedRebuttalEvidence()).containsExactly("k_motive");
        assertRule(() -> g.rebut("k_motive"), RuleViolation.ALREADY_TRIED);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 2);
    }

    @Test
    void 마지막_신뢰도로_물러나면_수사에서_빠진다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        for (String wrong : List.of("k_motive", "k_body", "k_cause", "k_alibi")) {
            g.rebut(wrong);
        }
        assertThat(g.credibility()).isEqualTo(1);
        Verdict v = g.retreat().orElseThrow();
        assertThat(v.ending()).isEqualTo(Verdict.Ending.CREDIBILITY_LOST);
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
    }

    @Test
    void 실패하면_조사로_돌아가_다시_할_수_있다_단서는_그대로_신뢰도는_다시_채운다() {
        Game g = collected();
        g.beginAccusation();
        g.accuse("n_culprit");
        g.rebut("k_trace");
        for (String wrong : List.of("k_motive", "k_body", "k_alibi", "k_other", "k_doc_note")) {
            g.rebut(wrong);
        }
        assertThat(g.failed()).isTrue();
        List<String> notebook = g.notebook();

        g.retry();
        assertThat(g.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(g.failed()).isFalse();
        assertThat(g.verdict()).isNull();
        assertThat(g.retries()).isEqualTo(1);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(g.notebook()).isEqualTo(notebook);
        // 최후의 반론은 처음부터: 깬 반론도, 헛짚은 증거도, 오간 말도 없다
        assertThat(g.rebuttalIndex()).isEqualTo(-1);
        assertThat(g.confrontLines()).isEmpty();
        assertThat(g.confrontPaused()).isFalse();
        g.beginAccusation();
        g.accuse("n_culprit");
        assertThat(g.currentClaim()).isEqualTo("범인의 기회 반론");
        assertThat(g.missedRebuttalEvidence()).isEmpty();
        g.rebut("k_trace");
        g.rebut("k_cause");
        assertThat(g.rebut("k_motive").orElseThrow().solved()).isTrue();
        // 해결한 판은 다시 할 수 없다
        assertRule(g::retry, RuleViolation.WRONG_PHASE);
        assertRule(g::giveUp, RuleViolation.WRONG_PHASE);
    }

    @Test
    void 조사_중에_신뢰도를_잃어도_다시_할_수_있고_진상을_보면_끝이다() {
        Game g = collected();
        for (String wrong : List.of("k_body", "k_cause", "k_motive", "k_alibi", "k_trace")) {
            g.contradict("k_other", wrong);
        }
        assertThat(g.failed()).isTrue();
        g.retry();
        assertThat(g.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        // 헛짚은 모순 증거는 그대로 남아 다시 받지 않는다
        assertRule(() -> g.contradict("k_other", "k_body"), RuleViolation.ALREADY_TRIED);

        // 다시 하는 판도 규칙은 같다
        assertThat(g.contradict("k_other", "k_doc_note")).isFalse();
        assertThat(g.contradict("k_alibi", "k_body")).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 2);
        assertRule(g::retry, RuleViolation.WRONG_PHASE);
        assertRule(g::giveUp, RuleViolation.WRONG_PHASE);
    }

    @Test
    void 진상을_보면_다시_할_수_없다() {
        Game g = collected();
        for (String wrong : List.of("k_body", "k_cause", "k_motive", "k_alibi", "k_trace")) {
            g.contradict("k_other", wrong);
        }
        g.giveUp();
        assertThat(g.failed()).isFalse();
        assertThat(g.phase()).isEqualTo(GamePhase.REVEAL);
        assertRule(g::retry, RuleViolation.WRONG_PHASE);
        assertRule(g::giveUp, RuleViolation.WRONG_PHASE);
    }

    @Test
    void 물러나기는_대결_중에만_된다() {
        Game g = collected();
        assertRule(g::retreat, RuleViolation.WRONG_PHASE);
        g.beginAccusation();
        assertRule(g::retreat, RuleViolation.WRONG_PHASE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 추궁은_용의자와_수첩의_단서로만_하고_대결은_취소할_수_없다() {
        Game g = collected();
        g.beginAccusation();
        assertRule(() -> g.accuse("i_doc"), RuleViolation.NOT_A_SUSPECT);
        g.accuse("n_culprit");
        assertRule(() -> g.rebut("k_confess"), RuleViolation.CLUE_NOT_IN_NOTEBOOK);
        assertRule(g::cancelAccusation, RuleViolation.WRONG_PHASE);
        assertRule(() -> g.investigate("p_start"), RuleViolation.WRONG_PHASE);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }
}
