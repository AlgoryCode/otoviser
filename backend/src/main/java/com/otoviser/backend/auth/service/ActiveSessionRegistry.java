package com.otoviser.backend.auth.service;

import com.otoviser.backend.auth.repository.RefreshTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Answers "is this access token's session still open?" so sign-out, "diğer cihazlardan çıkış yap" and password
 * changes take effect on the next request instead of when the 15-minute access token expires (as in AlgoryQR).
 *
 * <p>Answers are cached for a few seconds to keep this off the database on every request. Sessions ended in this
 * process are marked closed immediately. If the database cannot be reached the token is trusted (it is still
 * short-lived and signed): a DB hiccup must not sign every user out.
 */
@Slf4j
@Component
public class ActiveSessionRegistry {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    private static final int MAX_ENTRIES = 200_000;

    private final RefreshTokenRepository repository;
    private final ConcurrentHashMap<String, Entry> activeBySession = new ConcurrentHashMap<>();

    public ActiveSessionRegistry(RefreshTokenRepository repository) {
        this.repository = repository;
    }

    public boolean isActive(String sessionId) {
        if (sessionId == null) {
            return false;
        }
        Instant now = Instant.now();
        Entry cached = activeBySession.get(sessionId);
        if (cached != null && cached.until().isAfter(now)) {
            return cached.active();
        }
        try {
            boolean active = repository.existsLiveInSession(sessionId, now);
            if (activeBySession.size() >= MAX_ENTRIES) {
                activeBySession.clear();
            }
            activeBySession.put(sessionId, new Entry(active, now.plus(CACHE_TTL)));
            return active;
        } catch (RuntimeException exception) {
            log.warn("Session check unavailable, trusting token sessionId={}: {}", sessionId, exception.getMessage());
            return true;
        }
    }

    /** Call when sessions are revoked so this instance stops accepting their access tokens at once. */
    public void markEnded(Collection<String> sessionIds) {
        Instant until = Instant.now().plus(CACHE_TTL);
        sessionIds.forEach(id -> activeBySession.put(id, new Entry(false, until)));
    }

    public void markEnded(String sessionId) {
        if (sessionId != null) {
            activeBySession.put(sessionId, new Entry(false, Instant.now().plus(CACHE_TTL)));
        }
    }

    private record Entry(boolean active, Instant until) {
    }
}
