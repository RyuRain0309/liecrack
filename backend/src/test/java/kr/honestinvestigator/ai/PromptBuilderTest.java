package kr.honestinvestigator.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.honestinvestigator.ai.VoiceRequest.Turn;
import kr.honestinvestigator.game.ChatLimits;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.Clue;
import kr.honestinvestigator.scenario.model.Contradiction;
import kr.honestinvestigator.scenario.model.Defense;
import kr.honestinvestigator.scenario.model.Rebuttal;
import kr.honestinvestigator.scenario.model.Topic;
import org.junit.jupiter.api.Test;

/**
 * 프롬프트에는 그 인물이 지금 말해도 되는 것만 들어간다. 프롬프트 주입으로 캐내도 나올 것이 없어야 한다.
 */
class PromptBuilderTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");
    private static final ChatLimits LIMITS = new ChatLimits(200, 300, 12);

    private static Game case001() {
        CaseFile c = CATALOG.cases().get("case_001");
        Game g = new Game("p", c, CATALOG.maps().get(c.mapId()));
        g.start();
        return g;
    }

    @Test
    void 범인의_프롬프트에_진상과_잠긴_자백이_없다() {
        Game g = case001();
        g.ask("jeong_taeo", Topic.ALIBI);
        VoiceRequest r = g.prepareChat("jeong_taeo", "회장님을 죽였습니까?", LIMITS);
        String prompt = PromptBuilder.system(r);
        CaseFile c = g.caseFile();

        assertThat(prompt).contains("정태오", c.suspects().getFirst().persona(), "갑판 벤치에서 혼자 시가를");
        assertThat(prompt).doesNotContain("범인", c.truth().explanation());
        c.truth().timeline().forEach(e -> assertThat(prompt).doesNotContain(e.event()));
        for (Contradiction x : c.contradictions()) {
            assertThat(prompt).doesNotContain(x.reaction());
        }
        for (Clue clue : c.clues()) {
            boolean jeongTalk = clue.source().npcId() != null && clue.source().npcId().equals("jeong_taeo");
            if (!jeongTalk) {
                assertThat(prompt).as(clue.clueId()).doesNotContain(clue.text());
            }
        }
    }

    @Test
    void 털어놓을_수_있는_말은_주제_질문으로_얻을_수_있는_것과_같다() {
        Game g = case001();
        VoiceRequest r = g.prepareChat("jeong_taeo", "오늘 밤 어디 계셨습니까?", LIMITS);
        assertThat(r.revealable()).extracting(VoiceRequest.Fact::id)
                .containsExactly("c1_jeong_alibi", "c1_jeong_victim", "c1_jeong_night");
        assertThat(r.said()).isEmpty();
        assertThat(PromptBuilder.system(r)).contains("c1_jeong_alibi (요지: 정태오: 22시 이후 갑판 벤치에 있었다): ");
        assertThat(r.revealable().getFirst().gist()).isEqualTo("정태오: 22시 이후 갑판 벤치에 있었다");
    }

    @Test
    void 깨진_증언은_번복했다고_알려_준다() {
        Game g = case001();
        g.ask("jeong_taeo", Topic.ALIBI);
        g.investigate("deck_bench");
        g.contradict("c1_jeong_alibi", "c1_deck_bench");
        VoiceRequest r = g.prepareChat("jeong_taeo", "다시 묻겠습니다.", LIMITS);
        assertThat(r.said()).extracting(VoiceRequest.Fact::id).containsExactly("c1_jeong_alibi", "c1_jeong_lobby");
        assertThat(r.said().getFirst().note()).isEqualTo("증거로 반박당해 번복한 말");
        assertThat(PromptBuilder.system(r)).contains("(증거로 반박당해 번복한 말)");
    }

    @Test
    void 수사관의_프롬프트에는_자기_감정_결과가_들어간다() {
        Game g = case001();
        g.investigate("vip_suite_bed");
        g.analyze("ship_doctor", "c1_body");
        VoiceRequest r = g.prepareChat("ship_doctor", "사인을 다시 설명해 주세요.", LIMITS);
        assertThat(r.suspect()).isFalse();
        assertThat(r.said()).extracting(VoiceRequest.Fact::id).containsExactly("c1_cause_of_death");
        assertThat(PromptBuilder.system(r)).contains("탐정을 돕는");
    }

    @Test
    void 말투_입히기_프롬프트에는_이번에_할_말과_이미_한_말만_있고_털어놓을_목록은_없다() {
        Game g = case001();
        g.scriptedTalk("jeong_taeo", "ALIBI", null, null);
        Game.TalkTurn turn = g.scriptedTalk("jeong_taeo", "NIGHT", null, null);
        VoiceRequest r = g.prepareVoice(turn, LIMITS);
        String prompt = PromptBuilder.system(r);
        CaseFile c = g.caseFile();

        assertThat(prompt).contains("[이번에 할 말]", turn.lines().get(1).text(), "{\"reply\": \"인물의 말\"}");
        assertThat(prompt).doesNotContain("[털어놓을 수 있는 말]", "reveal", "범인", c.truth().explanation());
        // 아직 얻지 않은 정태오의 증언(피해자와의 관계)도 들어가지 않는다
        Clue victim = c.clues().stream().filter(x -> x.clueId().equals("c1_jeong_victim")).findFirst().orElseThrow();
        assertThat(prompt).doesNotContain(victim.text());
        for (Contradiction x : c.contradictions()) {
            assertThat(prompt).doesNotContain(x.reaction());
        }
    }

    /** 그 사람을 지목해 증거 없이 말을 건다(첫 반론 앞) */
    private static String accusedPrompt(String npcId) {
        Game g = case001();
        g.ask(npcId, Topic.ALIBI);
        g.beginAccusation();
        g.accuse(npcId);
        return PromptBuilder.system(g.prepareConfrontTalk("당신이 범인이지?", LIMITS));
    }

    @Test
    void 지목당한_사람의_프롬프트에는_지금_반론과_이미_한_말만_있고_범인인지는_없다() {
        CaseFile c = CATALOG.cases().get("case_001");
        String culprit = c.truth().culpritNpcId();
        for (String npcId : List.of(culprit, "han_jaemin")) {
            String prompt = accusedPrompt(npcId);
            String claim = npcId.equals(culprit) ? c.truth().rebuttals().getFirst().claim()
                    : c.truth().defenses().stream().filter(d -> d.npcId().equals(npcId)).findFirst().orElseThrow().claim();

            assertThat(prompt).as(npcId).contains("범인으로 지목했고", "[지목당한 뒤 네가 내세운 반론]", claim, "굽히지 않는다",
                    "{\"reply\": \"인물의 말\"}");
            assertThat(prompt).as(npcId).doesNotContain("[털어놓을 수 있는 말]", "reveal", "[이번에 할 말]",
                    c.truth().explanation(), c.truth().confession(), "진범", "무고");
            c.truth().timeline().forEach(e -> assertThat(prompt).doesNotContain(e.event()));
            for (Rebuttal r : c.truth().rebuttals()) {
                assertThat(prompt).doesNotContain(r.reply());
                if (!r.claim().equals(claim)) {
                    assertThat(prompt).as("지금 반론이 아닌 반론").doesNotContain(r.claim());
                }
            }
            for (Defense d : c.truth().defenses()) {
                if (!d.claim().equals(claim)) {
                    assertThat(prompt).as("다른 사람의 반론").doesNotContain(d.claim());
                }
            }
        }
        // 범인이든 아니든 역할과 규칙은 똑같다(말투로 티가 나지 않게)
        String rules = "[규칙]";
        String a = accusedPrompt(culprit);
        String b = accusedPrompt("han_jaemin");
        assertThat(a.substring(a.indexOf(rules))).isEqualTo(b.substring(b.indexOf(rules)));
    }

    @Test
    void 대결에서_증거를_내밀면_받아친_말에_말투만_입히고_내민_증거를_알려_준다() {
        Game g = case001();
        g.investigate("vip_suite_bed");
        g.beginAccusation();
        g.accuse("jeong_taeo");
        Game.ConfrontTurn turn = g.present("c1_body", "이걸 보고도 모른다고 하겠소?");
        VoiceRequest r = g.prepareConfrontVoice(turn, LIMITS);
        String prompt = PromptBuilder.system(r);
        CaseFile c = g.caseFile();

        assertThat(r.voiceOnly()).isTrue();
        assertThat(prompt).contains("[이번에 할 말]", "그게 내 말과 무슨 상관이오?", "[탐정이 방금 내민 증거]", "회장의 시신",
                "그것을 짚어 말해도 좋다", "{\"reply\": \"인물의 말\"}");
        assertThat(prompt).doesNotContain("[털어놓을 수 있는 말]", c.truth().explanation(), c.truth().confession());
        c.truth().rebuttals().forEach(x -> assertThat(prompt).doesNotContain(x.reply()));
        assertThat(PromptBuilder.messages(r).getLast().text()).isEqualTo("이걸 보고도 모른다고 하겠소? (회장의 시신)");
    }

    @Test
    void 자기소개_말투_입히기는_겉모습을_빼라고_하고_상대를_형사로_부르지_않게_한다() {
        Game g = case001();
        Game.TalkTurn turn = g.scriptedTalk("jeong_taeo", Game.INTRO, null, null);
        String prompt = PromptBuilder.system(g.prepareVoice(turn, LIMITS));
        assertThat(prompt).contains("옷차림이나 겉모습 묘사는 뺀다", "형사·경찰로 부르지 않는다", "따지거나 되묻는 말은 덧붙이지 않는다");
        // 다른 대본 대사에는 자기소개 설명이 붙지 않는다
        Game.TalkTurn alibi = g.scriptedTalk("jeong_taeo", "ALIBI", null, null);
        assertThat(PromptBuilder.system(g.prepareVoice(alibi, LIMITS))).doesNotContain("자기소개다");
    }

    @Test
    void 메시지는_탐정부터_번갈아_나오고_같은_쪽_말은_합친다() {
        VoiceRequest r = new VoiceRequest("A", "용의자", "-", "-", true, "-", "탐정", List.of(), List.of(),
                List.of(new Turn(false, "앞선 인물 말"), new Turn(true, "질문1"), new Turn(false, "대답1"),
                        new Turn(false, "대답2"), new Turn(true, "질문2")),
                "질문3");
        List<Turn> m = PromptBuilder.messages(r);
        assertThat(m).extracting(Turn::detective).containsExactly(true, false, true);
        assertThat(m.get(1).text()).isEqualTo("대답1\n대답2");
        assertThat(m.get(2).text()).isEqualTo("질문2\n질문3");
    }
}
