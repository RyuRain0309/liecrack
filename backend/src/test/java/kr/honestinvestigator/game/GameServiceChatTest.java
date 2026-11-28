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

    /** case_001: 시신만 조사하고 그 사람을 지목해 대결을 시작한다 */
    private static String confronting(GameService service, String npcId) {
        String id = service.create("case_001").gameId();
        service.act(id, g -> {
            g.start();
            g.investigate("vip_suite_bed");
            g.beginAccusation();
            g.accuse(npcId);
        });
        return id;
    }

    @Test
    void 대결에서는_내민_증거로_판정하고_AI는_받아친_말에만_말투를_입힌다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = confronting(service, "jeong_taeo");
        String claim = service.find(id).currentClaim();

        // AI가 단서를 털어놓았다고 해도 판정과 수첩은 서버가 정한 그대로다
        voice.next = new VoiceReply("시신이 내 말과 무슨 상관이오? 생사람 잡지 마시오.", List.of("c1_sat_call"));
        GameView v = service.rebut(id, "c1_body", "당신이 회장님을 이렇게 만들었소");

        VoiceRequest sent = voice.last.get();
        assertThat(sent.accused()).isTrue();
        assertThat(sent.voiceOnly()).isTrue();
        assertThat(sent.revealable()).isEmpty();
        assertThat(sent.deliver()).extracting(VoiceRequest.Fact::text)
                .containsExactly("그게 내 말과 무슨 상관이오? 생사람 잡지 마시오.");
        assertThat(sent.accusation().claim()).isEqualTo(claim);
        assertThat(sent.accusation().shown().gist()).isEqualTo("회장의 시신");
        assertThat(sent.message()).isEqualTo("당신이 회장님을 이렇게 만들었소 (회장의 시신)");

        assertThat(v.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(v.accusation().lines()).extracting(GameView.ConfrontLineView::text)
                .containsExactly(claim, "당신이 회장님을 이렇게 만들었소 (회장의 시신)",
                        "시신이 내 말과 무슨 상관이오? 생사람 잡지 마시오.");
        assertThat(v.accusation().lines().getLast().mark()).isEqualTo(Line.Mark.MISS);
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).doesNotContain("c1_sat_call");
        LeakCheck.assertNoLeak(service.find(id), v);
    }

    @Test
    void 대결에서_말투_입히기가_실패하거나_AI가_없으면_대본_대사를_그대로_둔다() {
        FakeVoice voice = new FakeVoice();
        voice.fail = true;
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = confronting(service, "jeong_taeo");
        GameView v = service.rebut(id, "c1_body", null);
        assertThat(v.accusation().lines()).extracting(GameView.ConfrontLineView::text)
                .endsWith("이걸 보십시오. (회장의 시신)", "그게 내 말과 무슨 상관이오? 생사람 잡지 마시오.");
        assertThat(service.find(id).chatCalls()).isZero();

        GameService offline = new GameService(SCENARIOS, NpcVoice.DISABLED, 200, 300, 12);
        String other = confronting(offline, "jeong_taeo");
        GameView w = offline.rebut(other, "c1_body", "보시오");
        assertThat(w.accusation().lines().getLast().text()).isEqualTo("그게 내 말과 무슨 상관이오? 생사람 잡지 마시오.");
    }

    @Test
    void 대결_중_증거_없이_한_말에는_AI가_받아치고_판정은_없다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 1, 300, 12);
        String id = confronting(service, "han_jaemin");
        String claim = service.find(id).currentClaim();

        voice.next = new VoiceReply("증거도 없이 저를 몰아가지 마세요.", List.of("c1_jaemin_heard"));
        GameView v = service.confrontTalk(id, "당신이 범인이지?");

        VoiceRequest sent = voice.last.get();
        assertThat(sent.accused()).isTrue();
        assertThat(sent.voiceOnly()).isFalse();
        assertThat(sent.revealable()).isEmpty();
        assertThat(sent.accusation()).isEqualTo(new VoiceRequest.Accusation(claim, null));
        assertThat(v.accusation().lines()).extracting(GameView.ConfrontLineView::text)
                .containsExactly(claim, "당신이 범인이지?", "증거도 없이 저를 몰아가지 마세요.");
        assertThat(v.accusation().confront().claim()).isEqualTo(claim);
        assertThat(v.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).containsExactly("c1_body");
        // AI 횟수를 다 쓰면 더 말할 수 없다(증거는 계속 내밀 수 있다)
        assertRule(() -> service.confrontTalk(id, "또 묻겠소"), RuleViolation.AI_LIMIT);
        LeakCheck.assertNoLeak(service.find(id), v);
    }

    @Test
    void AI가_없거나_실패하면_대결_중_증거_없이_말할_수_없다() {
        GameService offline = new GameService(SCENARIOS, NpcVoice.DISABLED, 200, 300, 12);
        String id = confronting(offline, "han_jaemin");
        assertRule(() -> offline.confrontTalk(id, "범인이지?"), RuleViolation.AI_UNAVAILABLE);

        FakeVoice voice = new FakeVoice();
        voice.fail = true;
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String other = confronting(service, "han_jaemin");
        assertRule(() -> service.confrontTalk(other, "범인이지?"), RuleViolation.AI_ERROR);
        assertThat(service.find(other).confrontLines()).hasSize(1);
        assertThat(service.find(other).chatCalls()).isZero();
    }

    private static GameView.PersonView person(GameView v, String npcId) {
        return v.people().stream().filter(p -> p.npcId().equals(npcId)).findFirst().orElseThrow();
    }

    @Test
    void 추천_질문의_대답은_대본으로_정해지고_AI는_말투만_입힌다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);

        // AI가 다른 단서를 털어놓았다고 해도 서버가 정한 단서만 기록된다
        voice.next = new VoiceReply("연회가 끝나고는 갑판 벤치에서 바람을 쐬었소.", List.of("c1_jeong_night"));
        GameView v = service.talk(id, "jeong_taeo", null, "ALIBI", null);

        VoiceRequest sent = voice.last.get();
        assertThat(sent.voiceOnly()).isTrue();
        assertThat(sent.revealable()).isEmpty();
        assertThat(sent.deliver()).extracting(VoiceRequest.Fact::id).containsExactly("c1_jeong_alibi");
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).containsExactly("c1_jeong_alibi");
        GameView.PersonView jeong = person(v, "jeong_taeo");
        assertThat(jeong.lines()).hasSize(2);
        assertThat(jeong.lines().get(1).text()).isEqualTo("연회가 끝나고는 갑판 벤치에서 바람을 쐬었소.");
        assertThat(jeong.lines().get(1).revealed()).containsExactly("c1_jeong_alibi");
        LeakCheck.assertNoLeak(service.find(id), v);
    }

    @Test
    void 말투_입히기가_실패하거나_AI가_없으면_대본_대사를_그대로_둔다() {
        FakeVoice voice = new FakeVoice();
        voice.fail = true;
        GameService service = new GameService(SCENARIOS, voice, 200, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);
        GameView v = service.talk(id, "jeong_taeo", null, "ALIBI", null);
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).containsExactly("c1_jeong_alibi");
        String scripted = person(v, "jeong_taeo").lines().get(1).text();
        assertThat(scripted).contains("갑판");

        GameService offline = new GameService(SCENARIOS, NpcVoice.DISABLED, 200, 300, 12);
        String other = offline.create("case_001").gameId();
        offline.act(other, Game::start);
        GameView w = offline.talk(other, "jeong_taeo", null, "ALIBI", null);
        assertThat(w.aiEnabled()).isFalse();
        assertThat(person(w, "jeong_taeo").lines().get(1).text()).isEqualTo(scripted);
    }

    @Test
    void 단서를_붙인_말은_문장을_질문으로_쓰고_AI_횟수를_다_쓰면_대본으로_답한다() {
        FakeVoice voice = new FakeVoice();
        GameService service = new GameService(SCENARIOS, voice, 1, 300, 12);
        String id = service.create("case_001").gameId();
        service.act(id, Game::start);
        service.act(id, g -> g.investigate("vip_suite_bed"));

        voice.next = new VoiceReply("사인은 진정제 과다로 보입니다.", List.of());
        GameView v = service.talk(id, "ship_doctor", "사인이 뭘까요?", null, "c1_body");
        assertThat(voice.last.get().message()).isEqualTo("사인이 뭘까요? (회장의 시신)");
        assertThat(v.notebook()).extracting(GameView.NoteView::clueId).contains("c1_cause_of_death");
        assertThat(person(v, "ship_doctor").lines().get(1).text()).isEqualTo("사인은 진정제 과다로 보입니다.");

        voice.last.set(null);
        GameView w = service.talk(id, "ship_doctor", null, "ADVICE", null);
        assertThat(voice.last.get()).as("횟수를 다 쓰면 AI를 부르지 않는다").isNull();
        assertThat(person(w, "ship_doctor").lines()).hasSize(4);
        assertRule(() -> service.talk(id, "ship_doctor", "x".repeat(301), null, "c1_body"), RuleViolation.BAD_MESSAGE);
    }
}
