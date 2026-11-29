package com.otoviser.backend.auth.service;

import com.otoviser.backend.auth.mail.VerificationMailSender;
import com.otoviser.backend.auth.model.PasswordChangeCode;
import com.otoviser.backend.auth.model.RevokeReason;
import com.otoviser.backend.auth.repository.PasswordChangeCodeRepository;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Password change confirmed with a 6-digit code mailed to the account (AlgoryQR's flow): request a code, then send
 * it with the new password twice. A code allows {@link #MAX_CODE_ATTEMPTS} wrong tries, a new one can be asked for
 * once a minute, and a successful change signs every other device out.
 */
@Service
public class PasswordChangeService {

    static final int MAX_CODE_ATTEMPTS = 5;
    static final Duration REQUEST_COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordChangeCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationMailSender mailSender;
    private final RefreshTokenService refreshTokenService;
    private final int codeValidityMinutes;

    public PasswordChangeService(
            UserRepository userRepository,
            PasswordChangeCodeRepository codeRepository,
            PasswordEncoder passwordEncoder,
            VerificationMailSender mailSender,
            RefreshTokenService refreshTokenService,
            @Value("${app.auth.password-change.code-validity-minutes:5}") int codeValidityMinutes
    ) {
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.refreshTokenService = refreshTokenService;
        this.codeValidityMinutes = codeValidityMinutes;
    }

    @Transactional
    public CodeResponse request(Long userId) {
        User user = load(userId);
        Instant now = Instant.now();
        List<PasswordChangeCode> pending = pending(userId);
        expireTimedOut(pending, now);
        boolean tooSoon = pending.stream().anyMatch(code -> code.getCreatedAt().isAfter(now.minus(REQUEST_COOLDOWN)));
        if (tooSoon) {
            throw new ApiException(ErrorCode.VERIFICATION_COOLDOWN);
        }
        revokeLive(pending, now);

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        codeRepository.save(PasswordChangeCode.builder()
                .userId(userId)
                .email(user.getEmail())
                .codeHash(passwordEncoder.encode(code))
                .status(PasswordChangeCode.PENDING)
                .createdAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(codeValidityMinutes)))
                .build());
        mailSender.send(VerificationMailSender.Kind.PASSWORD_CHANGE, user.getEmail(),
                EmailVerificationService.displayName(user), code, codeValidityMinutes);
        return new CodeResponse(maskEmail(user.getEmail()), codeValidityMinutes * 60, codeValidityMinutes);
    }

    /**
     * A wrong code must still count, and a revoke after too many must stick, though the call answers with an error.
     * {@code keepSessionId}: the device that made the change stays signed in; every other one is closed.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void confirm(Long userId, String keepSessionId, String code, String newPassword, String confirmPassword) {
        User user = load(userId);
        Instant now = Instant.now();
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new ApiException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        }
        List<PasswordChangeCode> pending = pending(userId);
        PasswordChangeCode match = match(pending, code, now);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(ErrorCode.PASSWORD_SAME_AS_OLD);
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        match.setStatus(PasswordChangeCode.USED);
        match.setUsedAt(now);
        revokeLive(pending, now);
        refreshTokenService.revokeAllExcept(userId, keepSessionId, RevokeReason.PASSWORD_CHANGED);
    }

    private PasswordChangeCode match(List<PasswordChangeCode> pending, String rawCode, Instant now) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ApiException(ErrorCode.VERIFICATION_CODE_INVALID);
        }
        String code = rawCode.trim();
        boolean matchedExpired = false;
        for (PasswordChangeCode candidate : pending) {
            boolean matches = passwordEncoder.matches(code, candidate.getCodeHash());
            if (!candidate.getExpiresAt().isAfter(now)) {
                candidate.setStatus(PasswordChangeCode.EXPIRED);
                matchedExpired = matchedExpired || matches;
                continue;
            }
            if (matches) {
                return candidate;
            }
        }
        if (matchedExpired) {
            throw new ApiException(ErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (recordFailure(pending, now)) {
            throw new ApiException(ErrorCode.VERIFICATION_LOCKED);
        }
        throw new ApiException(ErrorCode.VERIFICATION_CODE_INVALID);
    }

    /** Counts a wrong code against every live code; true once they were revoked for too many attempts. */
    private boolean recordFailure(List<PasswordChangeCode> pending, Instant now) {
        boolean exhausted = false;
        for (PasswordChangeCode candidate : pending) {
            if (!PasswordChangeCode.PENDING.equals(candidate.getStatus()) || candidate.isRevoked()) {
                continue;
            }
            candidate.setAttempts(candidate.getAttempts() + 1);
            if (candidate.getAttempts() >= MAX_CODE_ATTEMPTS) {
                candidate.revoke(now);
                exhausted = true;
            }
        }
        return exhausted;
    }

    private List<PasswordChangeCode> pending(Long userId) {
        return codeRepository.findByUserIdAndStatusAndRevokedFalseOrderByCreatedAtDesc(userId, PasswordChangeCode.PENDING);
    }

    private static void expireTimedOut(List<PasswordChangeCode> pending, Instant now) {
        pending.stream()
                .filter(code -> !code.getExpiresAt().isAfter(now))
                .forEach(code -> code.setStatus(PasswordChangeCode.EXPIRED));
    }

    private static void revokeLive(List<PasswordChangeCode> pending, Instant now) {
        pending.stream()
                .filter(code -> PasswordChangeCode.PENDING.equals(code.getStatus()) && !code.isRevoked())
                .forEach(code -> code.revoke(now));
    }

    private User load(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_REQUIRED));
    }

    static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 2) {
            return "*".repeat(Math.max(local.length(), 1)) + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + domain;
    }

    public record CodeResponse(String maskedEmail, int expiresInSeconds, int validityMinutes) {
    }
}
