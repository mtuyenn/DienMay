package com.dienmay.customer.reset;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PasswordResetRateLimiter {
    private final Clock clock;
    private final PasswordResetProperties properties;
    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    @Autowired
    public PasswordResetRateLimiter(ObjectProvider<Clock> clockProvider, PasswordResetProperties properties) {
        this(clockProvider.getIfAvailable(Clock::systemUTC), properties);
    }

    public PasswordResetRateLimiter(Clock clock, PasswordResetProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    public boolean tryConsume(String key) {
        if (key == null || key.isBlank()) {
            return true;
        }
        Instant now = clock.instant();
        Instant cutoff = now.minus(Duration.ofMinutes(Math.max(1, properties.getWindowMinutes())));
        int limit = Math.max(1, properties.getMaxRequestsPerWindow());
        if (buckets.size() >= Math.max(100, properties.getMaxRateEntries()) && !buckets.containsKey(key)) {
            pruneExpired(cutoff);
            if (buckets.size() >= Math.max(100, properties.getMaxRateEntries())) {
                return false;
            }
        }
        Deque<Instant> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private void pruneExpired(Instant cutoff) {
        buckets.forEach((k, deque) -> {
            synchronized (deque) {
                while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                    deque.pollFirst();
                }
                if (deque.isEmpty()) {
                    buckets.remove(k, deque);
                }
            }
        });
    }
}
