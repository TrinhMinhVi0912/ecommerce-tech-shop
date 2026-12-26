package com.trinhminhvi.techshop.features.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;

/**
 * In-memory sliding-window rate limiter for password reset requests.
 * Enforces max 3 requests per 15 minutes per email and per client IP.
 */
@Component
public class PasswordResetRateLimiter {

    public static final int MAX_REQUESTS_PER_WINDOW = 3;
    public static final Duration WINDOW = Duration.ofMinutes(15);

    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public void checkAndRecord(String email, String clientIp) {
        Instant now = Instant.now();
        String emailKey = "email:" + (email != null ? email.trim().toLowerCase(Locale.ROOT) : "");
        String ipKey = "ip:" + (clientIp != null && !clientIp.isBlank() ? clientIp.trim() : "unknown");

        boolean emailAllowed = allow(emailKey, now);
        boolean ipAllowed = allow(ipKey, now);

        if (!emailAllowed || !ipAllowed) {
            throw new BadRequestException(ErrorCode.TOO_MANY_RESET_REQUESTS);
        }
    }

    private boolean allow(String key, Instant now) {
        Deque<Instant> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            Instant cutoff = now.minus(WINDOW);
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_REQUESTS_PER_WINDOW) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
