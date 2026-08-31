package com.resolveai.auth;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_SECONDS = 300;

    private final Map<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public boolean isAllowed(String key) {
        cleanup();
        AttemptWindow window = attempts.computeIfAbsent(key, k -> new AttemptWindow());
        return window.count.get() < MAX_ATTEMPTS;
    }

    public void recordFailure(String key) {
        attempts.computeIfAbsent(key, k -> new AttemptWindow()).count.incrementAndGet();
    }

    public void reset(String key) {
        attempts.remove(key);
    }

    private void cleanup() {
        Instant cutoff = Instant.now().minusSeconds(WINDOW_SECONDS);
        attempts.entrySet().removeIf(e -> e.getValue().firstAttempt.isBefore(cutoff));
    }

    private static class AttemptWindow {
        private final Instant firstAttempt = Instant.now();
        private final AtomicInteger count = new AtomicInteger(0);
    }
}
