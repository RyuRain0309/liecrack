package kr.honestinvestigator.ai;

import static org.assertj.core.api.Assertions.assertThat;

import kr.honestinvestigator.game.ChatLimits;
import kr.honestinvestigator.game.Game;
import kr.honestinvestigator.game.GameService;
import kr.honestinvestigator.game.Line;
import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import org.junit.jupiter.api.Test;

/**
 * 대화가 매끄럽게 이어지는지: 보여 준 기록을 부정하지 않게, 회피·헛짚음 대사를 되풀이하지 않게, 막힌 감정은 무엇이 더 필요한지 짚게.
 */
class TalkSmoothnessTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");
    private static final ChatLimits LIMITS = new ChatLimits(200, 300, 12);

    private static Game case001() {
        CaseFile c = CATALOG.cases().get("case_001");
        Game g = new Game("p", c, CATALOG.maps().get(c.mapId()));
        g.start();
        return g;
    }

    /** 예비 카드 두 장(보안팀장 감정)까지 얻은 게임 */
    private static Game withCardOwner() {
        Game g = case001();
        g.investigate("vip_suite_bed");
        g.analyze("ship_doctor", "c1_body");
        g.investigate("security_card_log");
        g.analyze("security_chief", "c1_card_log");
        assertThat(g.notebook()).contains("c1_card_owner");
        return g;
    }

    @Test
    void 윤서진에게_예비_카드를_보여_주면_받은_카드를_어디_뒀는지_털어놓는다() {
        Game g = withCardOwner();
        Game.TalkTurn turn = g.scriptedTalk("yoon_seojin", null, "c1_card_owner", "카드를 받으셨습니까?");
        assertThat(g.notebook()).contains("c1_yoon_card");
        assertThat(turn.lines().getLast().text()).startsWith("네, 출항일에 예비 카드 한 장 받았어요.");
        // 보여 준 감정 결과가 프롬프트에 들어가고, 적힌 기록을 부정하지 말라고 한다
        String prompt = PromptBuilder.system(g.prepareVoice(turn, LIMITS));
        assertThat(prompt).contains("[탐정이 방금 보여 준 것]", "너에 관한 기록이어도 부정하지 않는다", "윤서진 비서와 정태오 이사님께");
    }

    @Test
    void 본_게_없는_기본_질문에는_회피_대신_정해_둔_대답을_하고_범위_핑계를_대지_말라고_한다() {
        Game g = case001();
        Game.TalkTurn turn = g.scriptedTalk("security_chief", "DUTY", null, null);
        assertThat(turn.lines().getLast().text()).startsWith("별일 없었습니다.");
        assertThat(g.notebook()).isEmpty();
        String prompt = PromptBuilder.system(g.prepareVoice(turn, LIMITS));
        // 회피 대사가 아니므로 '뜻만 전하라'는 설명은 붙지 않는다
        assertThat(prompt).contains("별일 없었습니다.", "질문을 되받아 옮기며 시작하지 않는다", "말할 수 있는 범위에 대한 설명")
                .doesNotContain("뜻만 짧게 전한다", "기록에 없는 일은 말씀드리기 어렵습니다");
        // 자유 질문 규칙에도 같은 뜻이 있다
        String free = PromptBuilder.system(g.prepareChat("security_chief", "오늘 밤 수상한 사람은 없었나요?", LIMITS));
        assertThat(free).contains("질문을 되받아 옮기며 시작하지 않는다", "모르거나 본 게 없으면 그렇다고 짧게 말하거나");
    }

    @Test
    void 할_말이_없는_단서에는_회피하되_같은_문장을_되풀이하지_말라고_한다() {
        Game g = case001();
        g.investigate("vip_suite_bed");
        Game.TalkTurn turn = g.scriptedTalk("jeong_taeo", null, "c1_body", null);
        assertThat(turn.lines().getLast().text()).isEqualTo("그런 건 내가 알 바 아니오.");
        String prompt = PromptBuilder.system(g.prepareVoice(turn, LIMITS));
        assertThat(prompt).contains("뜻만 짧게 전한다", "앞에서 한 말과 같은 문장을 되풀이하지 않는다", "따지거나 되묻는 말은 덧붙이지 않는다");
    }

    @Test
    void 아직_이어질_단서가_없는_감정은_더_알아_오라고_한다() {
        Game g = case001();
        g.investigate("radio_satellite_log");
        Game.TalkTurn turn = g.scriptedTalk("radio_officer", null, "c1_sat_log", null);
        assertThat(turn.lines().getLast().text()).contains("이어지는 이야기를 더 알아 오시면");
        assertThat(g.notebook()).doesNotContain("c1_sat_call");
    }

    @Test
    void 헛짚으면_받아치는_말에_그_증거를_짚게_하고_헛짚음_표시는_남는다() {
        Game g = case001();
        g.scriptedTalk("jeong_taeo", "ALIBI", null, null);
        g.investigate("vip_suite_bed");
        Game.TalkTurn turn = g.contradictTurn("c1_jeong_alibi", "c1_body");
        assertThat(turn.lines().getLast().mark()).isEqualTo(Line.Mark.MISS);
        VoiceRequest r = g.prepareVoice(turn, LIMITS);
        String prompt = PromptBuilder.system(r);
        assertThat(prompt).contains("모순이라며 내민 증거", "[탐정이 방금 보여 준 것]", "회장의 시신");

        g.applyVoice(turn, new VoiceReply("시신을 보여 준다고 내가 벤치에 없었다는 게 되오?", java.util.List.of()));
        assertThat(g.conversation("jeong_taeo").getLast().mark()).isEqualTo(Line.Mark.MISS);
    }

    @Test
    void 대본보다_지나치게_긴_대답은_쓰지_않는다() {
        Game g = case001();
        Game.TalkTurn turn = g.scriptedTalk("jeong_taeo", "ALIBI", null, null);
        int script = turn.lines().getLast().text().length();
        assertThat(GameService.fits(turn, "가".repeat(script))).isTrue();
        assertThat(GameService.fits(turn, "가".repeat(Math.max(script * 2, script + 80) + 1))).isFalse();
        assertThat(GameService.fits(turn, " ")).isFalse();
    }
}
