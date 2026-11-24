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

/** 자유 질문의 엔진 규칙(AI 호출 없이). */
class GameChatTest {

    private static final ChatLimits LIMITS = new ChatLimits(2, 20, 4);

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
    void 준비하면_인물에게_걸어가고_대화는_아직_바뀌지_않는다() {
        Game g = started();
        VoiceRequest r = g.prepareChat("n_culprit", "  어디 있었어요?  ", LIMITS);
        assertThat(g.roomId()).isEqualTo("r_mid");
        assertThat(r.message()).isEqualTo("어디 있었어요?");
        assertThat(r.npcName()).isEqualTo("범인");
        assertThat(r.persona()).isEqualTo("범인 말투");
        assertThat(r.revealable()).extracting(VoiceRequest.Fact::id).containsExactly("k_alibi");
        assertThat(g.conversation("n_culprit")).isEmpty();
    }

    @Test
    void 털어놓은_말은_후보_안에서만_수첩에_기록된다() {
        Game g = started();
        g.prepareChat("n_culprit", "어디 있었어요?", LIMITS);
        List<String> found = g.applyChat("n_culprit", "어디 있었어요?",
                new VoiceReply("중간 방에 있었어요.", List.of("k_alibi", "k_confess", "k_motive")));
        assertThat(found).containsExactly("k_alibi");
        assertThat(g.notebook()).containsExactly("k_alibi");
        List<Line> talk = g.conversation("n_culprit");
        assertThat(talk).hasSize(2);
        assertThat(talk.get(0).detective()).isTrue();
        assertThat(talk.get(1).text()).isEqualTo("중간 방에 있었어요.");
        assertThat(talk.get(1).revealed()).containsExactly("k_alibi");
        assertThat(g.chatCalls()).isEqualTo(1);
    }

    @Test
    void 최근_대화만_함께_보낸다() {
        Game g = started();
        g.ask("n_culprit", Topic.ALIBI);
        g.ask("n_culprit", Topic.VICTIM);
        g.ask("n_culprit", Topic.NIGHT);
        VoiceRequest r = g.prepareChat("n_culprit", "다시요", LIMITS);
        assertThat(r.history()).hasSize(4);
        assertThat(r.said()).extracting(VoiceRequest.Fact::id).containsExactly("k_alibi");
        assertThat(r.revealable()).isEmpty();
    }

    @Test
    void 질문_길이와_횟수를_제한한다() {
        Game g = started();
        assertRule(() -> g.prepareChat("n_culprit", "   ", LIMITS), RuleViolation.BAD_MESSAGE);
        assertRule(() -> g.prepareChat("n_culprit", "가".repeat(21), LIMITS), RuleViolation.BAD_MESSAGE);
        g.applyChat("n_culprit", "하나", new VoiceReply("네", List.of()));
        g.applyChat("n_culprit", "둘", new VoiceReply("네", List.of()));
        assertRule(() -> g.prepareChat("n_culprit", "셋", LIMITS), RuleViolation.AI_LIMIT);
    }

    @Test
    void 조사_중에만_물을_수_있다() {
        Game g = started();
        g.beginAccusation();
        assertRule(() -> g.prepareChat("n_culprit", "어디요", LIMITS), RuleViolation.WRONG_PHASE);
        assertRule(() -> g.prepareChat("n_ghost", "어디요", LIMITS), RuleViolation.WRONG_PHASE);
    }
}
