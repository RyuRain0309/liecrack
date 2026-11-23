package kr.honestinvestigator.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import kr.honestinvestigator.game.view.LeakCheck;
import kr.honestinvestigator.scenario.ScenarioCatalog;
import kr.honestinvestigator.scenario.ScenarioRegistry;
import kr.honestinvestigator.scenario.model.CaseFile;
import kr.honestinvestigator.scenario.model.GameMap;
import kr.honestinvestigator.scenario.model.InvestigationPoint;
import kr.honestinvestigator.scenario.model.Job;
import kr.honestinvestigator.scenario.model.Room;
import kr.honestinvestigator.scenario.model.Suspect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 완료 기준: 샘플 사건을 혼자 하기(3 AP, 이동 무료)로 끝까지 풀 수 있다.
 *
 * <p>모든 (플레이어 직업, 내부자) 조합 × 여러 시드로 한 판씩 돌린다(사건당 100판). 플레이어는 봇과 같은 순서로 조사하고
 * (새로 볼 것 → 안 가 본 지점 → 안 만난 인물), 찾은 것은 모두 공유하며, 회의에서는 거짓 보고에 이의를 건다.
 * 플레이어가 거짓을 골라내는 추리 자체는 사람 몫이므로 여기서는 정답을 아는 상태로 고른다(핵심 단서 거짓 우선).
 * 플레이어가 마지막에 모든 핵심 단서의 진짜 내용을 아는 판이 {@value #MIN_SUCCESS_PERCENT}% 이상이어야 한다.
 * 봇의 조사 순서와 내부자의 거짓말(라운드당 1개, 이의 제기는 2번)에 따라 일부 판은 핵심 단서 하나를 끝내 모를 수 있다.
 * 그건 의도된 긴장이고, 이 테스트는 그런 판이 지나치게 많아지는 밸런스 붕괴를 잡는다. 매 행동 뒤 화면 유출 검사도 한다.
 */
class SamplePlaythroughTest {

    private static final ScenarioCatalog CATALOG = ScenarioRegistry.load("classpath*:scenarios");
    private static final int SEEDS = 5;
    private static final int MIN_SUCCESS_PERCENT = 90;

    @ParameterizedTest
    @ValueSource(strings = {"case_001", "case_002"})
    void 모든_직업과_내부자_조합에서_끝까지_풀_수_있다(String caseId) {
        CaseFile c = CATALOG.cases().get(caseId);
        GameMap map = CATALOG.maps().get(c.mapId());
        List<String> failures = new ArrayList<>();
        int games = 0;
        for (Job player : map.jobs()) {
            for (Job insider : map.jobs()) {
                if (insider.jobId().equals(player.jobId())) {
                    continue;
                }
                for (int seed = 1; seed <= SEEDS; seed++) {
                    games++;
                    Game game = new Game("sim", c, map, 3, player.jobId(), insider.jobId(), new Random(seed));
                    List<String> missing = play(game);
                    if (!missing.isEmpty()) {
                        failures.add("%s/내부자 %s/시드 %d: 모르는 핵심 단서 %s"
                                .formatted(player.jobId(), insider.jobId(), seed, missing));
                    }
                    AccusationResult r = game.accuse(c.truth().culpritNpcId(), c.truth().motiveId(),
                            c.truth().methodId(), insider.jobId());
                    LeakCheck.assertNoLeak(game);
                    assertThat(r.investigatorsWin()).isTrue();
                    assertThat(r.bonusCount()).isEqualTo(AccusationResult.MAX_BONUS);
                }
            }
        }
        int successPercent = 100 * (games - failures.size()) / games;
        System.out.printf("%s: %d판 중 %d판에서 핵심 단서를 모두 앎 (%d%%)%n%s%n",
                caseId, games, games - failures.size(), successPercent, String.join("\n", failures));
        assertThat(successPercent).as("핵심 단서를 모두 아는 판의 비율. 실패: %s", failures)
                .isGreaterThanOrEqualTo(MIN_SUCCESS_PERCENT);
    }

    /** 한 판을 최종 지목 직전까지 진행하고, 플레이어가 끝내 진짜 내용을 모르는 핵심 단서를 돌려준다. */
    private static List<String> play(Game game) {
        CaseFile c = game.caseFile();
        String me = game.playerJobId();
        game.start();
        LeakCheck.assertNoLeak(game);
        while (game.phase() != GamePhase.FINAL_VOTE) {
            while (game.apOf(me) > 0 && act(game)) {
                LeakCheck.assertNoLeak(game);
            }
            game.endTurn();
            game.submitReport(game.reportCandidates(me));
            LeakCheck.assertNoLeak(game);
            challengeLies(game);
            game.proceed();
            LeakCheck.assertNoLeak(game);
        }
        return c.solutionPath().stream().filter(id -> !game.knows(me, id)).toList();
    }

    /** 플레이어 행동 한 번: 새로 볼 것 → 안 가 본 지점 → 안 만난 인물. 할 것이 없으면 false. */
    private static boolean act(Game game) {
        String me = game.playerJobId();
        GameMap map = game.map();
        for (PointStatus wanted : List.of(PointStatus.NEW_LEAD, PointStatus.NOT_VISITED)) {
            for (Room room : map.rooms()) {
                for (InvestigationPoint p : room.investigationPoints()) {
                    if (p.jobs().contains(me) && game.pointStatus(me, p.pointId()) == wanted) {
                        game.move(room.roomId());
                        game.investigate(p.pointId());
                        return true;
                    }
                }
            }
            for (Suspect s : game.caseFile().suspects()) {
                if (game.npcStatus(me, s.npcId()) == wanted) {
                    game.move(s.roomId());
                    game.talk(s.npcId());
                    return true;
                }
            }
        }
        return false;
    }

    /** 정답을 아는 상태로 거짓 보고에 이의를 건다. 핵심 단서에 대한 거짓을 먼저. */
    private static void challengeLies(Game game) {
        List<String> solution = game.caseFile().solutionPath();
        List<SharedEntry> lies = game.sharedEntries().stream()
                .filter(e -> e.falseVersion() && game.isChallengeable(e.entryId()))
                .sorted(Comparator.comparing(e -> solution.contains(e.clueId()) ? 0 : 1))
                .toList();
        for (SharedEntry lie : lies) {
            if (game.challengesLeft() == 0) {
                return;
            }
            if (!game.publicClueIds().contains(lie.clueId())) { // 이미 다른 직업이 진짜로 공유했으면 아낀다
                game.challenge(lie.entryId());
            }
        }
    }
}
