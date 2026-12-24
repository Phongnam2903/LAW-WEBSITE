package com.lawfirm.backend.common.security;

import com.lawfirm.backend.common.exception.BusinessRuleException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Fixed-window counters held in this instance's memory; several instances each count on their own. */
@Component
public class RateLimiter {

    private record Window(int count, Instant endsAt) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    /** Counts one hit and rejects it with 429 once more than {@code limit} hits fall in the window. */
    public void hit(String key, int limit, Duration window) {
        Instant now = Instant.now();
        Window current = windows.compute(key, (k, w) -> w == null || w.endsAt().isBefore(now)
                ? new Window(1, now.plus(window))
                : new Window(w.count() + 1, w.endsAt()));
        if (current.count() > limit) {
            throw BusinessRuleException.tooManyRequests();
        }
    }

    public void reset(String key) {
        windows.remove(key);
    }

    @Scheduled(fixedDelay = 600_000)
    void evictExpired() {
        Instant now = Instant.now();
        windows.values().removeIf(w -> w.endsAt().isBefore(now));
    }
}
