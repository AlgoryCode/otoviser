package com.otoviser.backend.auth.security;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing per account with an escalating lock (same rule as AlgoryQR): the first
 * {@code maxFailures} misses are free, then each further miss doubles the wait (1, 2, 4 … minutes, capped at
 * {@code maxLockMinutes}). A user who mistypes a few times is barely affected; a scripted attack runs into long waits.
 *
 * <p>State is in-process: it resets on restart and is not shared between instances.
 */
@Component
public class LoginAttemptGuard {

    private static final int MAX_TRACKED_ACCOUNTS = 100_000;

    private final int maxFailures;
    private final long maxLockMinutes;
    private final Clock clock;
    private final ConcurrentHashMap<String, Attempts> attemptsByAccount = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptGuard(
            @Value("${app.auth.login-max-failures:10}") int maxFailures,
            @Value("${app.auth.login-max-lock-minutes:15}") int maxLockMinutes
    ) {
        this(maxFailures, maxLockMinutes, Clock.systemUTC());
    }

    LoginAttemptGuard(int maxFailures, int maxLockMinutes, Clock clock) {
        this.maxFailures = maxFailures;
        this.maxLockMinutes = maxLockMinutes;
        this.clock = clock;
    }

    public void assertNotBlocked(String account) {
        Attempts attempts = attemptsByAccount.get(account);
        if (attempts == null || attempts.lockedUntil() == null) {
            return;
        }
        Instant now = clock.instant();
        if (attempts.lockedUntil().isAfter(now)) {
            long seconds = Math.max(1, Duration.between(now, attempts.lockedUntil()).toSeconds());
            throw new ApiException(ErrorCode.LOGIN_LOCKED, ErrorCode.LOGIN_LOCKED.messageKey(), humanize(seconds));
        }
    }

    public void registerFailure(String account) {
        if (attemptsByAccount.size() >= MAX_TRACKED_ACCOUNTS) {
            purgeIdle();
        }
        Instant now = clock.instant();
        attemptsByAccount.compute(account, (key, previous) -> {
            int failures = (previous == null ? 0 : previous.failures()) + 1;
            return new Attempts(failures, lockUntil(failures, now), now);
        });
    }

    public void reset(String account) {
        attemptsByAccount.remove(account);
    }

    /** Forgets accounts that have been quiet for twice the longest possible lock. */
    @Scheduled(fixedDelay = 10, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    void purgeIdle() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(maxLockMinutes * 2));
        attemptsByAccount.values().removeIf(attempts -> attempts.lastFailure().isBefore(cutoff));
    }

    private Instant lockUntil(int failures, Instant now) {
        int over = failures - maxFailures;
        if (over <= 0) {
            return null;
        }
        long minutes = Math.min(maxLockMinutes, 1L << Math.min(over - 1, 20));
        return now.plus(Duration.ofMinutes(minutes));
    }

    private static String humanize(long seconds) {
        if (seconds < 60) {
            return seconds + " saniye";
        }
        return ((seconds + 59) / 60) + " dakika";
    }

    private record Attempts(int failures, Instant lockedUntil, Instant lastFailure) {
    }
}
