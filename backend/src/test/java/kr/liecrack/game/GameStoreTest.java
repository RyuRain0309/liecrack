package kr.liecrack.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import kr.liecrack.ai.NpcVoice;
import kr.liecrack.scenario.ScenarioRegistry;
import org.junit.jupiter.api.Test;

class GameStoreTest {

    private static final ScenarioRegistry SCENARIOS = new ScenarioRegistry("classpath*:scenarios");

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-29T00:00:00Z"));

    private Game game(String id) {
        var c = SCENARIOS.cases().get("case_001");
        return new Game(id, c, SCENARIOS.maps().get(c.mapId()));
    }

    @Test
    void 오래_쉰_게임은_찾을_수_없다() {
        GameStore store = new GameStore(Duration.ofHours(2), 10, clock);
        store.put("a", game("a"));
        clock.advance(Duration.ofMinutes(119));
        assertThat(store.touch("a")).isPresent();
        clock.advance(Duration.ofMinutes(119)); // 방금 활동했으므로 아직 남아 있다
        assertThat(store.touch("a")).isPresent();
        clock.advance(Duration.ofHours(2));
        assertThat(store.touch("a")).isEmpty();
        assertThat(store.size()).isZero();
    }

    @Test
    void 새_게임을_넣을_때_오래_쉰_게임을_지운다() {
        GameStore store = new GameStore(Duration.ofHours(2), 10, clock);
        store.put("a", game("a"));
        store.put("b", game("b"));
        clock.advance(Duration.ofHours(1));
        store.touch("b");
        clock.advance(Duration.ofHours(1));
        store.put("c", game("c"));
        assertThat(store.size()).isEqualTo(2);
        assertThat(store.touch("a")).isEmpty();
        assertThat(store.touch("b")).isPresent();
    }

    @Test
    void 상한이_차면_가장_오래_쉰_게임부터_지운다() {
        GameStore store = new GameStore(Duration.ofHours(2), 2, clock);
        store.put("a", game("a"));
        clock.advance(Duration.ofMinutes(1));
        store.put("b", game("b"));
        clock.advance(Duration.ofMinutes(1));
        store.touch("a"); // a가 더 최근에 움직였다
        store.put("c", game("c"));
        assertThat(store.size()).isEqualTo(2);
        assertThat(store.touch("b")).isEmpty();
        assertThat(store.touch("a")).isPresent();
        assertThat(store.touch("c")).isPresent();
    }

    @Test
    void 지워진_게임에_행동하면_NOT_FOUND() {
        GameStore store = new GameStore(Duration.ofHours(2), 2000, clock);
        GameService service = new GameService(SCENARIOS, NpcVoice.DISABLED, new ChatLimits(200, 300, 12), store);
        String id = service.create("case_001").gameId();
        clock.advance(Duration.ofHours(3));
        assertThatThrownBy(() -> service.view(id)).isInstanceOf(NotFoundException.class);
    }
}
