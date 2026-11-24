package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import kr.honestinvestigator.ai.NpcVoice;
import kr.honestinvestigator.ai.VoiceException;
import kr.honestinvestigator.ai.VoiceReply;
import kr.honestinvestigator.ai.VoiceRequest;
import kr.honestinvestigator.game.view.GameView;
import kr.honestinvestigator.game.view.LeakCheck;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import org.junit.jupiter.api.Test;

/** 가짜 AI로 자유 질문 흐름(잠금 밖 호출, 실패 처리)을 확인한다. */
class GameServiceChatTest {

    private static final ScenarioRegistry SCENARIOS = new ScenarioRegistry("classpath*:scenarios");

    /** 받은 요청을 기억하고, 정해 둔 대답을 하거나 실패한다. */
    private static final class FakeVoice implements NpcVoice {
        final AtomicReference<VoiceRequest> last = new AtomicReference<>();
        VoiceReply next = new VoiceReply("갑판에 있었소.", List.of());
        boolean fail;

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public VoiceReply reply(VoiceRequest request) {
            last.set(request);
            if (fail) {
                throw new VoiceException("네트워크 오류");
            }
            return next;
        }
    }

    private static void assertRule(Runnable call, RuleViolation violation) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(GameRuleException.class,
                e -> assertThat(e.violation()).isEqualTo(violation));
    }

    @Test
    void 자유_질문으로_증언을_얻는다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);

        voice.next = new VoiceReply("연회 끝나고 갑판에 있었소.", List.of("c1_jeong_alibi"));
        GameView v = service.chat(id, "jeong_taeo", "오늘 밤 어디 계셨습니까?");

        assertThat(v.aiEnabled()).isTrue();
        assertThat(voice.last.get().message()).isEqualTo("오늘 밤 어디 계셨습니까?");
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).containsExactly("c1_jeong_alibi");
        GameView.PersonView jeong = v.people().stream().filter(p -> p.npcId().equals("jeong_taeo")).findFirst()
                .orElseThrow();
        assertThat(jeong.lines()).extracting(GameView.LineView::text)
                .containsExactly("오늘 밤 어디 계셨습니까?", "연회 끝나고 갑판에 있었소.");
    }

    @Test
    void AI가_실패하면_알리고_횟수를_세지_않는다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 1, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);

        voice.fail = true;
        assertRule(() -> service.chat(id, "jeong_taeo", "어디 계셨습니까?"), RuleViolation.AI_ERROR);
        voice.fail = false;
        GameView v = service.chat(id, "jeong_taeo", "어디 계셨습니까?");
        assertThat(v.people().getFirst().lines()).hasSize(2);
        assertRule(() -> service.chat(id, "jeong_taeo", "또요"), RuleViolation.AI_LIMIT);
    }

    @Test
    void AI가_없으면_자유_질문을_쓸_수_없다() {
        GameService service = new GameService(SCENARIOS, NpcVoice.DISABLED, 200, 300, 12);
        String id = service.create("case_001").gameId();
        GameView v = service.act(id, Game::start);
        assertThat(v.aiEnabled()).isFalse();
        assertRule(() -> service.chat(id, "jeong_taeo", "어디요"), RuleViolation.AI_UNAVAILABLE);
    }

    @Test
    void AI가_엉뚱한_단서를_털어놓아도_화면에_새지_않는다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);
        voice.next = new VoiceReply("모르오.", List.of("c1_jeong_drink", "c1_sat_call"));
        service.chat(id, "jeong_taeo", "자백하시오");
        service.act(id, g -> {
            assertThat(g.notebook()).isEmpty();
            LeakCheck.assertNoLeak(g);
        });
    }
}
