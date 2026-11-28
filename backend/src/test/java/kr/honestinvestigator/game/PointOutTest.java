package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import org.junit.jupiter.api.Test;

/** 채팅의 [모순 지적]: 증거를 첨부해 사람에게 내밀면 서버가 어긋나는 증언을 찾아 깨거나 헛짚음으로 본다. */
class PointOutTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");

    private static Game case001() {
        CaseFile c = CATALOG.cases().get("case_001");
        Game g = new Game("p", c, CATALOG.maps().get(c.mapId()));
        g.start();
        return g;
    }

    @Test
    void 어긋나는_증언이_있으면_그_증언을_깨고_털어놓은_말을_적는다() {
        Game g = case001();
        g.ask("jeong_taeo", kr.honestinvestigator.scenario.model.Topic.ALIBI);
        g.investigate("deck_bench");
        Game.TalkTurn turn = g.pointOut("jeong_taeo", "c1_deck_bench", "벤치는 젖어 있고 재떨이는 비어 있었소");
        assertThat(g.isBroken("c1_jeong_alibi")).isTrue();
        assertThat(turn.lines().getFirst().text()).isEqualTo("벤치는 젖어 있고 재떨이는 비어 있었소 (젖은 벤치, 빈 재떨이)");
        assertThat(turn.lines().get(1).mark()).isEqualTo(Line.Mark.BROKEN);
        assertThat(g.notebook()).contains("c1_jeong_lobby");
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY);
    }

    @Test
    void 어긋나는_증언이_없으면_헛짚고_같은_증거는_다시_내밀_수_없다() {
        Game g = case001();
        g.ask("jeong_taeo", kr.honestinvestigator.scenario.model.Topic.ALIBI);
        g.investigate("vip_suite_bed");
        Game.TalkTurn turn = g.pointOut("jeong_taeo", "c1_body", null);
        assertThat(turn.lines().getFirst().text()).isEqualTo("이건 당신 말과 맞지 않습니다. (회장의 시신)");
        assertThat(turn.lines().getLast().mark()).isEqualTo(Line.Mark.MISS);
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThat(g.missedOn("jeong_taeo")).containsExactly("c1_body");
        assertThatThrownBy(() -> g.pointOut("jeong_taeo", "c1_body", "다시"))
                .isInstanceOf(GameRuleException.class);
    }

    @Test
    void 아직_듣지_않은_증언은_깰_수_없고_승무원에게는_지적할_수_없다() {
        Game g = case001();
        g.investigate("deck_bench");
        g.pointOut("jeong_taeo", "c1_deck_bench", null);
        assertThat(g.isBroken("c1_jeong_alibi")).isFalse();
        assertThat(g.credibility()).isEqualTo(Game.MAX_CREDIBILITY - 1);
        assertThatThrownBy(() -> g.pointOut("ship_doctor", "c1_deck_bench", null)).isInstanceOf(GameRuleException.class);
    }
}
