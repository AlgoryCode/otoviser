package com.otoviser.backend.auth.service;

import com.otoviser.backend.auth.model.RefreshToken;
import com.otoviser.backend.auth.model.RevokeReason;
import com.otoviser.backend.auth.repository.RefreshTokenRepository;
import com.otoviser.backend.auth.web.ClientInfo;
import com.otoviser.backend.common.config.AppProperties;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.user.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Issues and rotates refresh tokens; one signed-in device is one session ({@code sessionId}) whose token changes on
 * every refresh. Mirrors AlgoryQR's session rules:
 * <ul>
 *   <li>the token a rotation replaced is still honoured for {@link #REFRESH_GRACE}, so a lost response or two
 *       parallel refreshes do not sign the user out;</li>
 *   <li>after that window it counts as stolen: the session is closed ({@link ErrorCode#SESSION_REUSED});</li>
 *   <li>refusals say why — {@code SESSION_EXPIRED}, {@code SESSION_REVOKED} or {@code SESSION_REUSED} — so the
 *       app can tell the user instead of failing silently.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    static final Duration REFRESH_GRACE = Duration.ofSeconds(60);
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final AppProperties properties;
    private final ActiveSessionRegistry activeSessions;

    @Transactional
    public IssuedRefreshToken startSession(User user, ClientInfo client) {
        return issue(user, UUID.randomUUID().toString(), client);
    }

    /** Consumes the token and issues its successor. A reuse revoke commits even though the caller gets an error. */
    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String token, ClientInfo client) {
        Instant now = Instant.now();
        RefreshToken stored = repository.findByTokenHash(hash(token))
                .orElseThrow(() -> new ApiException(ErrorCode.SESSION_EXPIRED));
        User user = stored.getUser();
        String sessionId = stored.getSessionId();

        if (!user.isActive()) {
            endSession(sessionId, now, RevokeReason.DEACTIVATED);
            throw new ApiException(ErrorCode.SESSION_REVOKED);
        }
        if (stored.getRevokedAt() != null) {
            return retryOrRefuse(stored, user, now, client);
        }
        if (!stored.getExpiresAt().isAfter(now)) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED);
        }
        stored.revoke(now, RevokeReason.ROTATED);
        return new Rotation(user, issue(user, sessionId, client));
    }

    /**
     * A token that was already exchanged. Inside the grace window the session simply gets a new pair (the successor
     * the client never received is dropped); outside it, or when the session was signed out, the answer says why.
     */
    private Rotation retryOrRefuse(RefreshToken stored, User user, Instant now, ClientInfo client) {
        String sessionId = stored.getSessionId();
        RevokeReason reason = stored.getRevokeReason() == null ? RevokeReason.ROTATED : stored.getRevokeReason();
        if (reason.signedOut()) {
            throw new ApiException(reason == RevokeReason.REUSED ? ErrorCode.SESSION_REUSED : ErrorCode.SESSION_REVOKED);
        }
        boolean sessionOpen = repository.existsLiveInSession(sessionId, now);
        if (!sessionOpen) {
            List<RevokeReason> reasons = repository.revokeReasonsInSession(sessionId);
            if (reasons.contains(RevokeReason.REUSED)) {
                throw new ApiException(ErrorCode.SESSION_REUSED);
            }
            if (reasons.stream().anyMatch(RevokeReason::signedOut)) {
                throw new ApiException(ErrorCode.SESSION_REVOKED);
            }
            throw new ApiException(ErrorCode.SESSION_EXPIRED);
        }
        if (stored.getRevokedAt().plus(REFRESH_GRACE).isAfter(now)) {
            repository.revokeSession(sessionId, now, RevokeReason.ROTATED);
            return new Rotation(user, issue(user, sessionId, client));
        }
        endSession(sessionId, now, RevokeReason.REUSED);
        log.warn("Rotated refresh token reused, session closed sessionId={} userId={}", sessionId, user.getId());
        throw new ApiException(ErrorCode.SESSION_REUSED);
    }

    /** Sign-out is idempotent: an unknown or already ended token is a no-op. Closes the token's whole session. */
    @Transactional
    public void revoke(String token) {
        repository.findByTokenHash(hash(token))
                .ifPresent(stored -> endSession(stored.getSessionId(), Instant.now(), RevokeReason.LOGOUT));
    }

    /** Signs the account out everywhere (account deactivated, password changed by an admin…). */
    @Transactional
    public void revokeAll(Long userId) {
        revokeAllExcept(userId, null, RevokeReason.REVOKED);
    }

    /**
     * Closes every open session of the account except {@code keepSessionId} ("diğer cihazlardan çıkış yap", or a
     * password change made from this device). Returns how many sessions were closed.
     */
    @Transactional
    public int revokeAllExcept(Long userId, String keepSessionId, RevokeReason reason) {
        Instant now = Instant.now();
        List<String> closed = repository.openSessionIds(userId).stream()
                .filter(id -> !id.equals(keepSessionId))
                .toList();
        closed.forEach(id -> repository.revokeSession(id, now, reason));
        activeSessions.markEnded(closed);
        return closed.size();
    }

    /** The account's open sessions, newest activity first. */
    @Transactional(readOnly = true)
    public List<RefreshToken> openSessions(Long userId) {
        return repository.findLiveForUser(userId, Instant.now());
    }

    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void purgeExpired() {
        repository.deleteExpired(Instant.now());
    }

    private void endSession(String sessionId, Instant now, RevokeReason reason) {
        repository.revokeSession(sessionId, now, reason);
        activeSessions.markEnded(sessionId);
    }

    private IssuedRefreshToken issue(User user, String sessionId, ClientInfo client) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        ClientInfo info = client == null ? ClientInfo.UNKNOWN : client;
        repository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .sessionId(sessionId)
                .expiresAt(Instant.now().plus(properties.jwt().refreshTokenTtl()))
                .ipAddress(info.ipAddress())
                .userAgent(info.userAgent())
                .device(info.device())
                .deviceType(info.deviceType())
                .build());
        return new IssuedRefreshToken(token, sessionId);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((token == null ? "" : token).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by every Java runtime", ex);
        }
    }

    public record IssuedRefreshToken(String value, String sessionId) {
    }

    public record Rotation(User user, IssuedRefreshToken next) {
    }
}
