package com.otoviser.backend.auth.service;

import com.otoviser.backend.auth.mail.VerificationMailSender;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.user.service.StaffService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

/**
 * E-mail verification for OtoViser businesses, as AlgoryQR does it for merchants: a 6-digit code (15 minutes) is
 * mailed at sign-up; until it is entered the business can only use the auth endpoints. Wrong codes are counted and
 * lock verification for a while; a new code can be requested once a minute.
 */
@Slf4j
@Service
public class EmailVerificationService {

    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationMailSender mailSender;
    private final EmailVerificationGate gate;
    private final boolean enabled;
    private final int codeValidityMinutes;
    private final int maxAttempts;
    private final int lockMinutes;

    public EmailVerificationService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            VerificationMailSender mailSender,
            EmailVerificationGate gate,
            @Value("${app.auth.email-verification.enabled:true}") boolean enabled,
            @Value("${app.auth.email-verification.code-validity-minutes:15}") int codeValidityMinutes,
            @Value("${app.auth.email-verification.max-attempts:5}") int maxAttempts,
            @Value("${app.auth.email-verification.lock-minutes:15}") int lockMinutes
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.gate = gate;
        this.enabled = enabled;
        this.codeValidityMinutes = codeValidityMinutes;
        this.maxAttempts = maxAttempts;
        this.lockMinutes = lockMinutes;
    }

    /** Only businesses verify their e-mail; customers and workshop accounts never do (same split as AlgoryQR). */
    public boolean appliesTo(Role role) {
        return enabled && role == Role.PROVIDER;
    }

    /** Sign-up: marks the new account unverified and mails the first code. A mail failure does not undo sign-up. */
    @Transactional
    public void startFor(User user) {
        if (!appliesTo(user.getRole())) {
            return;
        }
        user.setEmailVerified(false);
        try {
            issueCode(user, Instant.now());
        } catch (RuntimeException ex) {
            log.error("First verification code could not be sent userId={}: {}", user.getId(), ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Status status(Long userId) {
        return toStatus(load(userId));
    }

    @Transactional
    public Status request(Long userId) {
        User user = load(userId);
        requireApplies(user);
        if (!user.isEmailVerified()) {
            sendWithCooldown(user);
        }
        return toStatus(user);
    }

    /** Public "kodu tekrar gönder" from the sign-in screen; silent for unknown or verified addresses. */
    @Transactional(noRollbackFor = ApiException.class)
    public void resend(String email) {
        userRepository.findByEmail(StaffService.normalizeEmail(email))
                .filter(user -> appliesTo(user.getRole()) && !user.isEmailVerified() && user.isActive())
                .ifPresent(this::sendWithCooldown);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Status verify(Long userId, String code) {
        User user = load(userId);
        requireApplies(user);
        if (!user.isEmailVerified()) {
            apply(user, code);
        }
        return toStatus(user);
    }

    /** Public: verify from the sign-in screen after a login answered {@code EMAIL_NOT_VERIFIED}. */
    @Transactional(noRollbackFor = ApiException.class)
    public Status verifyByEmail(String email, String code) {
        User user = userRepository.findByEmail(StaffService.normalizeEmail(email))
                .filter(found -> appliesTo(found.getRole()) && found.isActive())
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_CODE_INVALID));
        if (!user.isEmailVerified()) {
            apply(user, code);
        }
        return toStatus(user);
    }

    private void sendWithCooldown(User user) {
        Instant now = Instant.now();
        requireNotLocked(user, now);
        if (user.getEmailVerificationSentAt() != null && user.getEmailVerificationSentAt().plus(RESEND_COOLDOWN).isAfter(now)) {
            throw new ApiException(ErrorCode.VERIFICATION_COOLDOWN);
        }
        issueCode(user, now);
    }

    private void apply(User user, String rawCode) {
        Instant now = Instant.now();
        requireNotLocked(user, now);
        if (user.getEmailVerificationCodeHash() == null || user.getEmailVerificationExpiresAt() == null
                || !user.getEmailVerificationExpiresAt().isAfter(now)) {
            throw new ApiException(ErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (rawCode == null || !passwordEncoder.matches(rawCode.trim(), user.getEmailVerificationCodeHash())) {
            int attempts = user.getEmailVerificationAttempts() + 1;
            user.setEmailVerificationAttempts(attempts);
            if (attempts >= maxAttempts) {
                user.setEmailVerificationCodeHash(null);
                user.setEmailVerificationExpiresAt(null);
                user.setEmailVerificationLockedUntil(now.plus(Duration.ofMinutes(lockMinutes)));
                throw new ApiException(ErrorCode.VERIFICATION_LOCKED);
            }
            throw new ApiException(ErrorCode.VERIFICATION_CODE_INVALID);
        }
        user.setEmailVerified(true);
        user.setEmailVerificationCodeHash(null);
        user.setEmailVerificationExpiresAt(null);
        user.setEmailVerificationAttempts(0);
        user.setEmailVerificationLockedUntil(null);
        gate.markVerified(user.getId());
    }

    private void issueCode(User user, Instant now) {
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setEmailVerificationAttempts(0);
        user.setEmailVerificationLockedUntil(null);
        user.setEmailVerificationCodeHash(passwordEncoder.encode(code));
        user.setEmailVerificationExpiresAt(now.plus(Duration.ofMinutes(codeValidityMinutes)));
        user.setEmailVerificationSentAt(now);
        mailSender.send(VerificationMailSender.Kind.EMAIL_VERIFICATION, user.getEmail(), displayName(user), code, codeValidityMinutes);
    }

    private void requireNotLocked(User user, Instant now) {
        Instant lockedUntil = user.getEmailVerificationLockedUntil();
        if (lockedUntil != null && lockedUntil.isAfter(now)) {
            throw new ApiException(ErrorCode.VERIFICATION_LOCKED);
        }
    }

    private void requireApplies(User user) {
        if (!appliesTo(user.getRole())) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_VERIFIED);
        }
    }

    private User load(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_REQUIRED));
    }

    static String displayName(User user) {
        String name = user.getFullName();
        return name == null || name.isBlank() ? "Kullanıcı" : name.trim();
    }

    private static Status toStatus(User user) {
        return new Status(user.isEmailVerified(), user.getEmail(), user.isEmailVerified() ? null : user.getEmailVerificationExpiresAt());
    }

    public record Status(boolean verified, String email, Instant expiresAt) {
    }
}
