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
