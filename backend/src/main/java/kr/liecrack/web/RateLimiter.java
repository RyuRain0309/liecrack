package kr.liecrack.web;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** 키(클라이언트 IP)마다 최근 {@code window} 안의 요청을 {@code limit}개까지 받는다(슬라이딩 윈도). */
public class RateLimiter {

    /** 기록이 이만큼 쌓이면 창 밖으로 나간 키를 한꺼번에 지운다 */
    private static final int PURGE_AT = 10_000;

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final Map<String, Deque<Long>> hits = new HashMap<>();

    public RateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /** 받을 수 있으면 기록하고 true, 한도를 넘었으면 false. */
    public synchronized boolean tryAcquire(String key) {
        long now = clock.millis();
        if (hits.size() >= PURGE_AT) {
            hits.values().removeIf(q -> {
                drop(q, now);
                return q.isEmpty();
            });
        }
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        drop(q, now);
        if (q.size() >= limit) {
            return false;
        }
        q.addLast(now);
        return true;
    }

    private void drop(Deque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() >= windowMillis) {
            q.removeFirst();
        }
    }
}
