package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.honestinvestigator.game.view.GameView;
import kr.honestinvestigator.game.view.LeakCheck;
import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import org.junit.jupiter.api.Test;

/**
 * 2단계 완료 기준: 샘플 사건을 라운드당 3 AP(이동 무료)로 끝까지 풀 수 있다.
 * 각 직업은 차례마다 계획된 행동만 하고, 리포트에서는 찾은 단서를 모두 공유한다.
 * 모든 행동 뒤에 화면 데이터 유출 검사를 한다.
 */
class SamplePlaythroughTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");

    private Game game;
    private final List<String> foundLog = new ArrayList<>();

    private void newGame(String caseId) {
        CaseFile c = CATALOG.cases().get(caseId);
        game = new Game("play", c, CATALOG.maps().get(c.mapId()), 3);
        LeakCheck.assertNoLeak(game);
        game.start();
        LeakCheck.assertNoLeak(game);
    }

    /** 한 라운드: 직업 순서대로 계획된 행동("move x", "investigate x", "talk x")을 하고 모두 공유한다. */
    private void round(Map<String, String> plan) {
        while (game.phase() == GamePhase.INVESTIGATE) {
            String job = game.activeJobId();
            String actions = plan.getOrDefault(job, "");
            for (String action : actions.split(";")) {
                if (!action.isBlank()) {
                    act(action.trim());
                    LeakCheck.assertNoLeak(game);
                }
            }
            game.endTurn();
            LeakCheck.assertNoLeak(game);
        }
        while (game.phase() == GamePhase.REPORT) {
            game.submitReport(game.reportCandidates(game.activeJobId()));
            LeakCheck.assertNoLeak(game);
        }
    }

    private void act(String action) {
        String[] parts = action.split(" ");
        ActionResult r = switch (parts[0]) {
            case "move" -> game.move(parts[1]);
            case "investigate" -> game.investigate(parts[1]);
            case "talk" -> game.talk(parts[1]);
            default -> throw new IllegalArgumentException(action);
        };
        r.newClueIds().forEach(id -> foundLog.add(game.round() + ":" + id));
    }

    private static Map<String, String> plan(String... jobAndActions) {
        Map<String, String> plan = new LinkedHashMap<>();
        for (int i = 0; i < jobAndActions.length; i += 2) {
            plan.put(jobAndActions[i], jobAndActions[i + 1]);
        }
        return plan;
    }

    private void assertSolutionPublic() {
        assertThat(game.phase()).isEqualTo(GamePhase.FINAL_VOTE);
        assertThat(game.publicClueIds()).containsAll(game.caseFile().solutionPath());
    }

    @Test
    void case_001_마지막_나이트캡을_끝까지_푼다() {
        newGame("case_001");

        round(plan(
                "security_chief", "move security_office; investigate security_cctv_monitor; move radio_room;"
                        + " investigate radio_satellite_log; investigate radio_wifi_console",
                "ship_doctor", "move vip_suite; investigate vip_suite_bed; move infirmary; investigate infirmary_cabinet;"
                        + " move deck; talk jeong_taeo",
                "detective", "move deck; talk jeong_taeo; investigate deck_bench"));
        assertThat(foundLog).contains("1:c1_cctv_lobby", "1:c1_sat_call", "1:c1_wifi_trace",
                "1:c1_cause_of_death", "1:c1_empty_ampoules", "1:c1_jeong_alibi", "1:c1_deck_bench",
                "1:c1_jeong_seasick");

        round(plan(
                "ship_doctor", "move infirmary; investigate infirmary_logbook",
                "purser", "move security_office; investigate security_card_log"));
        assertThat(foundLog).contains("2:c1_infirmary_visit", "2:c1_spare_card");

        round(plan("detective", "move deck; talk jeong_taeo"));
        assertThat(foundLog).contains("3:c1_jeong_confront");

        assertSolutionPublic();
        game.accuse("jeong_taeo", "m_cover_fraud", "x_sedative_glass");
        GameView.RevealView reveal = LeakCheck.assertNoLeak(game).reveal();
        assertThat(reveal.investigatorsWin()).isTrue();
        assertThat(reveal.bonusCount()).isEqualTo(2);
        assertThat(reveal.solution()).allMatch(s -> s.sharedRound() != null);
    }

    @Test
    void case_002_정전_2분을_끝까지_푼다() {
        newGame("case_002");

        round(plan(
                "security_chief", "move engine_room; investigate engine_fuse_panel; move restaurant; talk seo_haneul",
                "detective", "move engine_room; investigate engine_stairs"));
        assertThat(foundLog).contains("1:c2_breaker_log", "1:c2_cause_of_death", "1:c2_case_missing",
                "1:c2_key_returned");

        round(plan("radio_officer", "move radio_room; investigate radio_internal_switchboard"));
        assertThat(foundLog).contains("2:c2_lure_call");

        round(plan(
                "purser", "investigate lobby_front_desk",
                "detective", "move engine_room; investigate engine_tool_locker"));
        assertThat(foundLog).contains("3:c2_shift_roster", "3:c2_grease_glove");

        round(plan(
                "radio_officer", "move radio_room; investigate radio_satellite_log",
                "security_chief", "move deck; investigate deck_lifeboat_station"));
        assertThat(foundLog).contains("4:c2_debt_messages", "4:c2_hidden_case");

        assertSolutionPublic();
        game.accuse("ryu_jihwan", "m_debt", "x_blackout_push");
        assertThat(LeakCheck.assertNoLeak(game).reveal().investigatorsWin()).isTrue();
    }
}
