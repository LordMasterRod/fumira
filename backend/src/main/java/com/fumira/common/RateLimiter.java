package com.fumira.common;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Limite les tentatives par clé (adresse IP ou e-mail), en mémoire. */
@Component
public class RateLimiter {
    private static final long WINDOW = Duration.ofMinutes(15).toMillis();
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public void check(String key, int max) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < now - WINDOW) q.pollFirst();
            if (q.size() >= max) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Trop de tentatives. Réessayez dans 15 minutes.");
            }
            q.addLast(now);
        }
    }

    @Scheduled(fixedDelay = 900_000)
    void clean() {
        long limit = System.currentTimeMillis() - WINDOW;
        hits.values().removeIf(q -> {
            synchronized (q) { return q.isEmpty() || q.peekLast() < limit; }
        });
    }
}
