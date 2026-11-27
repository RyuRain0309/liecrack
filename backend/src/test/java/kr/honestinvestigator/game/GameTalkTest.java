package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.honestinvestigator.ai.VoiceReply;
import kr.honestinvestigator.ai.VoiceRequest;
import kr.honestinvestigator.scenario.Fixtures;
import kr.honestinvestigator.scenario.model.Topic;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * 채팅에서 답이 대본으로 정해진 말(추천 질문, 단서 첨부)과 말투 입히기의 엔진 규칙(AI 호출 없이).
 * fixtures/tiny: i_doc 감정(k_body) → k_cause, i_doc에게 k_trace를 보이면 → k_doc_note, 범인 ALIBI → k_alibi
 */
class GameTalkTest {

    private static final ChatLimits LIMITS = new ChatLimits(2, 50, 4);

    private static Game started() {
        Game g = new Game("g", Fixtures.tinyCase(), Fixtures.tinyMap());
        g.start();
        return g;
    }

    private static void assertRule(ThrowingCallable call, RuleViolation violation) {
        assertThatThrownBy(call).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(violation));
    }

    @Test
    void 추천_질문은_그_주제를_묻는_것과_같다() {
        Game g = started();
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", "ALIBI", null, null);
        assertThat(g.notebook()).containsExactly("k_alibi");
        assertThat(turn.from()).isZero();
        assertThat(turn.lines()).hasSize(2);
        assertThat(turn.lines().getFirst().text()).isEqualTo(Topic.ALIBI.question());
        assertThat(turn.lines().get(1).revealed()).containsExactly("k_alibi");
        assertThat(g.topicProgress("n_culprit", Topic.ALIBI)).isNotEqualTo(Game.Progress.NOT_YET);
    }

    @Test
    void 처음_만난_사람은_자기소개를_하고_단서는_생기지_않는다() {
        Game g = started();
        assertThat(g.met("n_culprit")).isFalse();
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", Game.INTRO, null, null);
        assertThat(turn.lines().getFirst().text()).isEqualTo(Game.INTRO_QUESTION);
        assertThat(turn.lines().get(1).text()).startsWith("범인입니다.");
        assertThat(turn.lines().get(1).revealed()).isEmpty();
        assertThat(g.met("n_culprit")).isTrue();
        assertThat(g.notebook()).isEmpty();

        g.scriptedTalk("i_doc", Game.INTRO, null, null);
        assertThat(g.conversation("i_doc").getLast().text()).contains("시신 감정");
    }

    @Test
    void 승무원에게_조언을_구하는_추천_질문() {
        Game g = started();
        Game.TalkTurn turn = g.scriptedTalk("i_doc", Game.ADVICE, null, null);
        assertThat(turn.lines().getFirst().text()).isEqualTo(Game.ADVICE_QUESTION);
        assertThat(turn.lines().get(1).text()).contains("현장");
    }

    @Test
    void 없는_추천_질문이나_빈_말은_받지_않는다() {
        Game g = started();
        assertRule(() -> g.scriptedTalk("n_culprit", "WEATHER", null, null), RuleViolation.WRONG_TOPIC);
        assertRule(() -> g.scriptedTalk("i_doc", "ALIBI", null, null), RuleViolation.WRONG_TOPIC);
        assertRule(() -> g.scriptedTalk("n_culprit", null, null, "아무 말"), RuleViolation.BAD_MESSAGE);
        assertThat(g.conversation("n_culprit")).isEmpty();
    }

    @Test
    void 승무원에게_단서를_붙이면_감정하고_그_단서에_대한_증언도_한다() {
        Game g = started();
        g.investigate("p_start");
        Game.TalkTurn analysis = g.scriptedTalk("i_doc", null, "k_body", null);
        assertThat(analysis.lines().getFirst().text()).isEqualTo("이것 좀 봐 주시겠습니까? (시신)");
        assertThat(g.notebook()).contains("k_cause");
        assertThat(g.log().getLast().text()).contains("감정 결과");

        g.investigate("p_mid");
        g.scriptedTalk("i_doc", null, "k_trace", "이 흔적은 뭘까요?");
        assertThat(g.notebook()).contains("k_doc_note");
        assertThat(g.conversation("i_doc").get(2).text()).isEqualTo("이 흔적은 뭘까요? (흔적)");
    }

    @Test
    void 승무원이_볼_수_없는_단서는_벌점_없이_거절한다() {
        Game g = started();
        g.investigate("p_end");
        g.scriptedTalk("i_doc", null, "k_motive", null);
        assertThat(g.conversation("i_doc").getLast().text()).contains("제 분야는 시신 감정");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 용의자에게_단서를_붙이면_보여_주며_묻는다() {
        Game g = started();
        g.investigate("p_end");
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", null, "k_motive", null);
        assertThat(turn.lines().getFirst().text()).startsWith("이것에 대해 아시는 게 있습니까?");
        assertThat(turn.lines()).hasSize(2);
        assertRule(() -> g.scriptedTalk("n_culprit", null, "k_confess", null), RuleViolation.CLUE_NOT_IN_NOTEBOOK);
    }

    @Test
    void 말투_재료에는_이번에_할_말과_이미_한_말만_있고_새로_털어놓을_말은_없다() {
        Game g = started();
        g.scriptedTalk("n_culprit", "ALIBI", null, null);
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", "VICTIM", null, null);
        VoiceRequest r = g.prepareVoice(turn, LIMITS);
        assertThat(r.voiceOnly()).isTrue();
        assertThat(r.message()).isEqualTo(Topic.VICTIM.question());
        assertThat(r.revealable()).isEmpty();
        assertThat(r.deliver()).extracting(VoiceRequest.Fact::text)
                .containsExactly(turn.lines().get(1).text());
        assertThat(r.said()).extracting(VoiceRequest.Fact::id).containsExactly("k_alibi");
        assertThat(r.history()).hasSize(2);
    }

    @Test
    void 말투를_입히면_대본_대사_자리에_한_줄로_들어가고_얻은_단서_표시는_그대로다() {
        Game g = started();
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", "ALIBI", null, null);
        boolean applied = g.applyVoice(turn, new VoiceReply("그 시각엔 중간 방에 있었소.", List.of("k_motive")));
        assertThat(applied).isTrue();
        List<Line> talk = g.conversation("n_culprit");
        assertThat(talk).hasSize(2);
        assertThat(talk.get(1).text()).isEqualTo("그 시각엔 중간 방에 있었소.");
        assertThat(talk.get(1).revealed()).containsExactly("k_alibi");
        assertThat(g.notebook()).containsExactly("k_alibi");
        assertThat(g.chatCalls()).isEqualTo(1);
    }

    @Test
    void 그사이_대화가_바뀌면_말투를_입히지_않고_대본_대사를_둔다() {
        Game g = started();
        Game.TalkTurn first = g.scriptedTalk("n_culprit", "ALIBI", null, null);
        g.scriptedTalk("n_culprit", "VICTIM", null, null);
        assertThat(g.prepareVoice(first, LIMITS)).isNull();
        assertThat(g.applyVoice(first, new VoiceReply("바뀐 말", List.of()))).isFalse();
        assertThat(g.conversation("n_culprit")).extracting(Line::text).doesNotContain("바뀐 말");
        assertThat(g.chatCalls()).isZero();
    }

    @Test
    void AI_횟수를_다_쓰면_말투_재료를_만들지_않는다() {
        Game g = started();
        Game.TalkTurn turn = g.scriptedTalk("n_culprit", "ALIBI", null, null);
        assertThat(g.prepareVoice(turn, new ChatLimits(0, 50, 4))).isNull();
    }
}
