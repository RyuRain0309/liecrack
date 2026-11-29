package kr.liecrack.game;

import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 진행 중인 게임을 메모리에 보관한다(서버 재시작 시 사라짐).
 * 마지막 활동 뒤 {@code idleTimeout}이 지나면 지우고, {@code maxGames}개가 차면 가장 오래 쉰 게임부터 지운다.
 * 지우는 일은 새 게임을 넣을 때 하므로 따로 도는 작업이 없다(게임이 늘어나는 건 새 게임뿐이라 충분하다).
 */
public class GameStore {

    private record Entry(Game game, long lastActive) {
    }

    private final Map<String, Entry> games = new ConcurrentHashMap<>();
    private final Duration idleTimeout;
    private final int maxGames;
    private final Clock clock;

    public GameStore(Duration idleTimeout, int maxGames, Clock clock) {
        if (maxGames < 1) {
            throw new IllegalArgumentException("maxGames는 1 이상: " + maxGames);
        }
        this.idleTimeout = idleTimeout;
        this.maxGames = maxGames;
        this.clock = clock;
    }

    public synchronized void put(String gameId, Game game) {
        removeExpired();
        while (games.size() >= maxGames) {
            games.entrySet().stream()
                    .min(Comparator.comparingLong(e -> e.getValue().lastActive()))
                    .ifPresent(e -> games.remove(e.getKey()));
        }
        games.put(gameId, new Entry(game, clock.millis()));
    }

    /** 게임을 찾고 마지막 활동 시각을 지금으로 바꾼다. 쉰 시간이 다 된 게임은 없는 것으로 본다. */
    public Optional<Game> touch(String gameId) {
        long now = clock.millis();
        Entry entry = games.computeIfPresent(gameId,
                (id, e) -> expired(e, now) ? null : new Entry(e.game(), now));
        return Optional.ofNullable(entry).map(Entry::game);
    }

    public int size() {
        return games.size();
    }

    private void removeExpired() {
        long now = clock.millis();
        games.values().removeIf(e -> expired(e, now));
    }

    private boolean expired(Entry e, long now) {
        return now - e.lastActive() >= idleTimeout.toMillis();
    }
}
