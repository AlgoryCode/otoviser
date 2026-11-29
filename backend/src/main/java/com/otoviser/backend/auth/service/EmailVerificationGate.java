package com.otoviser.backend.auth.service;

import com.otoviser.backend.user.repository.UserRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Is this business still waiting for e-mail verification?" for every request; verified accounts never go back,
 * so they are remembered for good, pending ones for a few seconds.
 */
@Component
public class EmailVerificationGate {

    private static final Duration PENDING_TTL = Duration.ofSeconds(15);

    private final UserRepository userRepository;
    private final Set<Long> verified = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<Long, Instant> pendingUntil = new ConcurrentHashMap<>();

    public EmailVerificationGate(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean isPending(Long userId) {
        if (userId == null || verified.contains(userId)) {
            return false;
        }
        Instant cached = pendingUntil.get(userId);
        if (cached != null && cached.isAfter(Instant.now())) {
            return true;
        }
        boolean pending = userRepository.findById(userId).map(user -> !user.isEmailVerified()).orElse(false);
        if (pending) {
            pendingUntil.put(userId, Instant.now().plus(PENDING_TTL));
        } else {
            pendingUntil.remove(userId);
            verified.add(userId);
        }
        return pending;
    }

    public void markVerified(Long userId) {
        pendingUntil.remove(userId);
        verified.add(userId);
    }
}
