package kr.honestinvestigator.game.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GamePhase;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.game.Verdict;
import kr.honestinvestigator.game.view.GameView.NoteView;
import kr.honestinvestigator.game.view.GameView.PersonView;
import kr.honestinvestigator.scenario.Fixtures;
import kr.honestinvestigator.scenario.model.ClueKind;
import kr.honestinvestigator.scenario.model.Topic;
import org.junit.jupiter.api.Test;

class GameViewMapperTest {

    private final GameViewMapper mapper = new GameViewMapper();

    private static Game started() {
        Game g = new Game("g1", Fixtures.tinyCase(), Fixtures.tinyMap());
        g.start();
        return g;
    }

    private static NoteView note(GameView v, String clueId) {
        return v.notebook().stream().filter(n -> n.clueId().equals(clueId)).findFirst().orElseThrow();
    }

    private static PersonView person(GameView v, String npcId) {
        return v.people().stream().filter(p -> p.npcId().equals(npcId)).findFirst().orElseThrow();
    }

    @Test
    void 사건_소개에는_공개_정보만_있다() {
        Game g = new Game("g1", Fixtures.tinyCase(), Fixtures.tinyMap());
        GameView v = mapper.toView(g, false);
        assertThat(v.phase()).isEqualTo(GamePhase.CASE_INTRO);
        assertThat(v.caseInfo().title()).isEqualTo("테스트 사건");
        assertThat(v.caseInfo().victimFoundAt()).isEqualTo("시작 · 시작 지점");
        assertThat(v.caseInfo().detectiveName()).isEqualTo("탐정");
        assertThat(v.plan()).isNull();
        assertThat(v.notebook()).isEmpty();
        assertThat(v.people()).extracting(PersonView::npcId).containsExactly("n_culprit", "n_other", "i_doc");
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 평면도에는_모든_방과_지점과_인물이_있다() {
        Game g = started();
        g.investigate("p_end");
        GameView v = mapper.toView(g, false);
        assertThat(v.plan().cols()).isEqualTo(3);
        assertThat(v.plan().currentRoomId()).isEqualTo("r_end");
        assertThat(v.plan().rooms()).extracting(GameView.PlanRoom::roomId).containsExactly("r_start", "r_mid", "r_end");
        assertThat(v.plan().rooms().get(0).people()).containsExactly("i_doc");
        assertThat(v.plan().rooms().get(0).adjacent()).contains("r_mid");
        assertThat(v.plan().rooms().get(2).points().getFirst().visited()).isTrue();
        assertThat(v.plan().rooms().get(1).points().getFirst().visited()).isFalse();
    }

    @Test
    void 수첩에는_출처와_증언_여부가_붙는다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.ask("n_culprit", Topic.ALIBI);
        GameView v = mapper.toView(g, false);

        assertThat(note(v, "k_body").source()).isEqualTo("시작 · 시작 지점");
        assertThat(note(v, "k_body").statement()).isFalse();
        assertThat(note(v, "k_cause").source()).isEqualTo("의사(선의)의 감정");
        assertThat(note(v, "k_cause").about()).isEqualTo("k_body");
        assertThat(note(v, "k_body").about()).isNull();
        NoteView alibi = note(v, "k_alibi");
        assertThat(alibi.kind()).isEqualTo(ClueKind.TESTIMONY);
        assertThat(alibi.source()).isEqualTo("범인의 말");
        assertThat(alibi.speakerNpcId()).isEqualTo("n_culprit");
        assertThat(alibi.statement()).isTrue();
        assertThat(alibi.broken()).isFalse();
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 단서에는_그림을_고를_출처가_있다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.ask("n_culprit", Topic.ALIBI);
        GameView v = mapper.toView(g, false);
        NoteView body = note(v, "k_body");
        assertThat(body.sourceType()).isEqualTo(kr.honestinvestigator.scenario.model.SourceType.POINT);
        assertThat(body.pointId()).isEqualTo("p_start");
        assertThat(body.npcId()).isNull();
        assertThat(note(v, "k_cause").npcId()).isEqualTo("i_doc");
        assertThat(note(v, "k_alibi").npcId()).isEqualTo("n_culprit");
        assertThat(note(v, "k_alibi").pointId()).isNull();
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 처음_보는_사람에게는_자기소개를_먼저_청하고_만나면_빠진다() {
        Game g = started();
        PersonView before = person(mapper.toView(g, false), "n_culprit");
        assertThat(before.met()).isFalse();
        assertThat(before.suggestions().getFirst().id()).isEqualTo(Game.INTRO);
        g.scriptedTalk("n_culprit", Game.INTRO, null, null);
        PersonView after = person(mapper.toView(g, false), "n_culprit");
        assertThat(after.met()).isTrue();
        assertThat(after.suggestions()).extracting(GameView.SuggestionView::id).doesNotContain(Game.INTRO);
        assertThat(mapper.toView(g, false).caseInfo().victimPointId()).isEqualTo("p_start");
    }

    @Test
    void 직접_물어서_답을_얻었거나_얻을_것_없이_물어본_주제는_추천_질문에서_빠진다() {
        Game g = started();
        // 직접 물어서(자유 질문) 알리바이 증언을 얻었다: 알리바이 추천 질문은 빠진다
        g.prepareChat("n_other", "그때 어디 계셨소?", new kr.honestinvestigator.game.ChatLimits(200, 300, 12));
        g.applyChat("n_other", "그때 어디 계셨소?", new kr.honestinvestigator.ai.VoiceReply("저는 끝 방에 있었어요.", List.of("k_other")));
        assertThat(person(mapper.toView(g, false), "n_other").suggestions()).extracting(GameView.SuggestionView::id)
                .containsExactly("VICTIM", "NIGHT");
        // 얻을 증언이 없는 주제는 한 번 물으면 빠진다
        g.ask("n_other", Topic.VICTIM);
        assertThat(person(mapper.toView(g, false), "n_other").suggestions()).extracting(GameView.SuggestionView::id)
                .containsExactly("NIGHT");
    }

    @Test
    void 인물은_대화_기록과_주제_진척을_보여_준다() {
        Game g = started();
        g.ask("n_culprit", Topic.ALIBI);
        PersonView culprit = person(mapper.toView(g, false), "n_culprit");
        assertThat(culprit.suspect()).isTrue();
        assertThat(culprit.specialty()).isNull();
        assertThat(culprit.roomName()).isEqualTo("중간");
        assertThat(culprit.lines()).hasSize(2);
        assertThat(culprit.lines().get(1).revealed()).containsExactly("k_alibi");
        // 답을 얻은 주제(알리바이)는 추천 질문에서 빠진다
        assertThat(culprit.suggestions()).extracting(GameView.SuggestionView::id).containsExactly("VICTIM", "NIGHT");
        assertThat(culprit.suggestions().getFirst().question()).isEqualTo(Topic.VICTIM.question());

        PersonView doc = person(mapper.toView(g, false), "i_doc");
        assertThat(doc.title()).isEqualTo("선의");
        // 아직 말을 나누지 않은 승무원: 자기소개, 주제 두 개, 조언 구하기
        assertThat(doc.suggestions()).extracting(GameView.SuggestionView::id)
                .containsExactly("INTRO", "DUTY", "PASSENGERS", "ADVICE");
        assertThat(doc.suggestions().getLast().question()).isEqualTo(Game.ADVICE_QUESTION);
        assertThat(doc.specialty()).isEqualTo("시신 감정");
    }

    @Test
    void 헛짚은_증거와_깨진_증언이_표시된다() {
        Game g = started();
        g.investigate("p_start");
        g.investigate("p_end");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.ask("n_culprit", Topic.ALIBI);
        g.contradict("k_alibi", "k_motive");
        GameView v = mapper.toView(g, false);
        assertThat(note(v, "k_alibi").missed()).containsExactly("k_motive");
        assertThat(person(v, "n_culprit").lines().getLast().mark()).isEqualTo(Line.Mark.MISS);
        assertThat(v.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        LeakCheck.assertNoLeak(g, v);

        g.contradict("k_alibi", "k_trace");
        v = mapper.toView(g, false);
        assertThat(note(v, "k_alibi").broken()).isTrue();
        assertThat(note(v, "k_confess").source()).isEqualTo("범인이 털어놓음");
        assertThat(note(v, "k_confess").corrects()).isEqualTo("k_alibi");
        assertThat(note(v, "k_alibi").corrects()).isNull();
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 추궁_화면에는_용의자만_있고_대결에서는_지금_반론까지만_보인다() {
        Game g = started();
        g.beginAccusation();
        GameView v = mapper.toView(g, false);
        // 모두를 모은 로비 장면을 그리도록 평면도는 그대로 보낸다
        assertThat(v.plan()).isNotNull();
        assertThat(v.accusation().suspects()).extracting(GameView.Option::id).containsExactly("n_culprit", "n_other");
        assertThat(v.accusation().confront()).isNull();
        LeakCheck.assertNoLeak(g, v);

        g.accuse("n_culprit");
        v = mapper.toView(g, false);
        GameView.ConfrontView c = v.accusation().confront();
        assertThat(c.accusedId()).isEqualTo("n_culprit");
        assertThat(c.accusedName()).isEqualTo("범인");
        assertThat(c.label()).isEqualTo("기회");
        assertThat(c.number()).isEqualTo(1);
        assertThat(c.total()).isEqualTo(3);
        assertThat(c.claim()).isEqualTo("범인의 기회 반론");
        assertThat(v.accusation().lines()).containsExactly(
                new GameView.ConfrontLineView("n_culprit", "범인의 기회 반론", Line.Mark.NONE, true));
        assertThat(v.confrontPaused()).isFalse();
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 범인이_아닌_사람과_맞설_때도_대결_화면은_범인과_맞설_때와_모양이_같다() {
        Game right = started();
        Game wrong = started();
        for (Game g : List.of(right, wrong)) {
            g.investigate("p_end");
            g.beginAccusation();
        }
        right.accuse("n_culprit");
        wrong.accuse("n_other");
        // 범인에게는 틀린 증거, 범인이 아닌 사람에게는 무엇이든 헛짚는다
        right.rebut("k_motive");
        wrong.rebut("k_motive");

        GameView.ConfrontView r = mapper.toView(right, false).accusation().confront();
        GameView.ConfrontView w = mapper.toView(wrong, false).accusation().confront();
        assertThat(w.label()).isEqualTo(r.label());
        assertThat(w.number()).isEqualTo(r.number());
        assertThat(w.total()).isEqualTo(r.total());
        assertThat(w.missed()).isEqualTo(r.missed());
        assertThat(w.claim()).isEqualTo("다른 사람의 반론");
        assertThat(mapper.toView(wrong, false).accusation().lines()).extracting(GameView.ConfrontLineView::mark)
                .containsExactly(Line.Mark.NONE, Line.Mark.NONE, Line.Mark.MISS);
        assertThat(wrong.credibility()).isEqualTo(right.credibility());
        LeakCheck.assertNoLeak(right);
        LeakCheck.assertNoLeak(wrong);
    }

    @Test
    void 대결에서_물러나면_조사_화면에_물러났다고_알리고_다시_오면_앞선_대결의_말을_보낸다() {
        Game g = started();
        g.beginAccusation();
        g.accuse("n_culprit");
        g.retreat();
        GameView v = mapper.toView(g, false);
        assertThat(v.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(v.plan()).isNotNull();
        assertThat(v.accusation()).isNull();
        assertThat(v.confrontPaused()).isTrue();
        assertThat(v.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        LeakCheck.assertNoLeak(g, v);

        // 다시 고르는 중: 맞서는 대결은 없고, 앞서 오간 말(반론과 물러난 말)은 남는다
        g.beginAccusation();
        v = mapper.toView(g, false);
        assertThat(v.accusation().confront()).isNull();
        assertThat(v.accusation().lines()).extracting(GameView.ConfrontLineView::npcId)
                .containsExactly("n_culprit", null);
        assertThat(v.confrontPaused()).isTrue();
        LeakCheck.assertNoLeak(g, v);
    }

    @Test
    void 범인이_아닌_사람과_맞서다_끝나면_마무리에_대결_기록과_지목한_사람이_남는다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.investigate("p_end");
        g.ask("n_culprit", Topic.ALIBI);
        g.beginAccusation();
        g.accuse("n_other");
        for (String evidence : List.of("k_body", "k_cause", "k_trace", "k_motive", "k_alibi")) {
            g.rebut(evidence);
        }
        GameView v = mapper.toView(g, false);
        assertThat(v.phase()).isEqualTo(GamePhase.REVEAL);
        assertThat(v.plan()).isNull();
        assertThat(v.accusation().confront().accusedId()).isEqualTo("n_other");
        assertThat(v.accusation().lines()).last()
                .isEqualTo(new GameView.ConfrontLineView("n_other", "다른 사람의 반박 대사", Line.Mark.MISS, false));
        // 실패 화면: 재도전할 수 있으므로 진상도, 지목이 틀렸는지도 보내지 않는다
        assertThat(v.failed()).isTrue();
        assertThat(v.reveal()).isNull();
        LeakCheck.assertNoLeak(g, v);

        // 진상 보기를 고르면 결과 화면을 보낸다
        g.giveUp();
        v = mapper.toView(g, false);
        assertThat(v.failed()).isFalse();
        assertThat(v.reveal().ending()).isEqualTo(Verdict.Ending.WRONG_CULPRIT);
        assertThat(v.reveal().accusedId()).isEqualTo("n_other");
    }

    @Test
    void 조사_중에_신뢰도를_잃고_끝나면_지목_정보는_없다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.investigate("p_end");
        g.ask("n_culprit", Topic.ALIBI);
        g.ask("n_other", Topic.ALIBI);
        g.askAbout("i_doc", "k_trace");
        for (String wrong : List.of("k_body", "k_cause", "k_motive", "k_alibi", "k_trace")) {
            g.contradict("k_other", wrong);
        }
        GameView v = mapper.toView(g, false);
        assertThat(v.failed()).isTrue();
        assertThat(v.reveal()).isNull();
        assertThat(v.accusation()).isNull();
        LeakCheck.assertNoLeak(g, v);
        g.giveUp();
        assertThat(mapper.toView(g, false).reveal().ending()).isEqualTo(Verdict.Ending.CREDIBILITY_LOST);
    }

    @Test
    void 재도전해서_해결하면_결과_화면에_재도전_횟수가_남는다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.investigate("p_end");
        g.beginAccusation();
        g.accuse("n_other");
        for (String evidence : List.of("k_body", "k_cause", "k_trace", "k_motive")) {
            g.rebut(evidence);
        }
        g.retreat();
        assertThat(mapper.toView(g, false).failed()).isTrue();

        g.retry();
        GameView v = mapper.toView(g, false);
        assertThat(v.phase()).isEqualTo(GamePhase.INVESTIGATE);
        assertThat(v.failed()).isFalse();
        assertThat(v.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
        assertThat(v.confrontPaused()).isFalse();
        LeakCheck.assertNoLeak(g, v);

        g.beginAccusation();
        g.accuse("n_culprit");
        g.rebut("k_trace");
        g.rebut("k_cause");
        g.rebut("k_motive");
        assertThat(mapper.toView(g, false).reveal().retries()).isEqualTo(1);
    }

    @Test
    void 결과_화면에는_진상과_놓친_거짓말이_있다() {
        Game g = started();
        g.investigate("p_start");
        g.analyze("i_doc", "k_body");
        g.investigate("p_mid");
        g.investigate("p_end");
        g.beginAccusation();
        g.accuse("n_culprit");
        g.rebut("k_trace");
        g.rebut("k_cause");
        g.rebut("k_motive");

        GameView v = mapper.toView(g, false);
        GameView.RevealView r = v.reveal();
        // 마무리 장면: 마지막 반론을 깬 대답과 자백까지 대결 기록이 남는다
        assertThat(v.accusation().lines()).extracting(GameView.ConfrontLineView::text)
                .endsWith("범인의 최종 자백");
        assertThat(v.accusation().confront().number()).isEqualTo(3);
        assertThat(r.ending()).isEqualTo(Verdict.Ending.SOLVED);
        assertThat(r.culpritName()).isEqualTo("범인");
        assertThat(r.culpritId()).isEqualTo("n_culprit");
        assertThat(r.accusedId()).isEqualTo("n_culprit");
        assertThat(r.explanation()).isEqualTo("진상 설명 본문");
        assertThat(r.confession()).isEqualTo("범인의 최종 자백");
        assertThat(r.timeline()).hasSize(1);
        assertThat(r.timeline().getFirst().roomName()).isEqualTo("중간");
        assertThat(r.timeline().getFirst().npcId()).isEqualTo("n_culprit");
        assertThat(r.rebuttals().get(0).claim()).isEqualTo("범인의 기회 반론");
        assertThat(r.rebuttals().get(0).titles()).containsExactly("범인의 자백", "흔적");
        assertThat(r.brokenCount()).isZero();
        assertThat(r.contradictionCount()).isEqualTo(1);
        assertThat(r.missedLies()).singleElement().satisfies(m -> {
            assertThat(m.speakerName()).isEqualTo("범인");
            assertThat(m.statementTitle()).isEqualTo("범인 알리바이");
            assertThat(m.evidenceTitles()).containsExactly("흔적", "의사 소견");
        });
    }
}
