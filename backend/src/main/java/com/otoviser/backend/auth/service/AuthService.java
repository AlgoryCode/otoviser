package com.otoviser.backend.auth.service;

import com.otoviser.backend.auth.dto.AuthResponse;
import com.otoviser.backend.auth.dto.ChangePasswordRequest;
import com.otoviser.backend.auth.dto.LoginRequest;
import com.otoviser.backend.auth.dto.RefreshTokenRequest;
import com.otoviser.backend.auth.dto.RegisterRequest;
import com.otoviser.backend.auth.model.RevokeReason;
import com.otoviser.backend.auth.security.LoginAttemptGuard;
import com.otoviser.backend.auth.web.ClientInfo;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.market.dto.CustomerRegisterRequest;
import com.otoviser.backend.market.dto.ProviderRegisterRequest;
import com.otoviser.backend.market.service.BusinessService;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.security.JwtService;
import com.otoviser.backend.user.dto.UserResponse;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.user.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final BusinessService businessService;
    private final LoginAttemptGuard loginAttemptGuard;
    private final EmailVerificationService emailVerificationService;

    /** Compared against when the e-mail is unknown, so a miss costs as much time as a wrong password. */
    private volatile String dummyHash;

    /**
     * Open workshop sign-up exists only to create the first admin; after that admins add staff accounts.
     * OtoViser customers and providers do not count: they sign up on their own at any time.
     */
    public boolean setupRequired() {
        return userRepository.countByRoleIn(Role.WORKSHOP) == 0;
    }

    /** OtoViser customer sign-up. */
    @Transactional
    public AuthResponse registerCustomer(CustomerRegisterRequest request, ClientInfo client) {
        User user = userRepository.save(User.builder()
                .email(uniqueEmail(request.email()))
                .fullName(request.fullName().trim())
                .phone(request.phone().trim())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.CUSTOMER)
                .build());
        return authenticated(user, refreshTokenService.startSession(user, client));
    }

    /** OtoViser business sign-up: the owner account and its listed business, sharing one business UUID. */
    @Transactional
    public AuthResponse registerProvider(ProviderRegisterRequest request, ClientInfo client) {
        User user = userRepository.save(User.builder()
                .businessUuid(UUID.randomUUID())
                .email(uniqueEmail(request.email()))
                .fullName(request.fullName().trim())
                .phone(request.business().phone().trim())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.PROVIDER)
                .build());
        businessService.create(user, request.business());
        // Businesses confirm their e-mail first (AlgoryQR): the session works, but only for /auth until then.
        emailVerificationService.startFor(user);
        return authenticated(user, refreshTokenService.startSession(user, client));
    }

    private String uniqueEmail(String email) {
        String normalized = StaffService.normalizeEmail(email);
        if (userRepository.existsByEmail(normalized)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        return normalized;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, ClientInfo client) {
        if (!setupRequired()) {
            throw new ApiException(ErrorCode.REGISTRATION_CLOSED);
        }
        User user = userRepository.save(User.builder()
                .businessUuid(UUID.randomUUID())
                .email(StaffService.normalizeEmail(request.email()))
                .fullName(request.fullName().trim())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.ADMIN)
                .build());
        return authenticated(user, refreshTokenService.startSession(user, client));
    }

    /**
     * Same work and same answer whether the account is missing or the password is wrong, so neither the message nor
     * the response time reveals which e-mails are registered. Repeated misses lock the account for a while.
     */
    @Transactional
    public AuthResponse login(LoginRequest request, ClientInfo client) {
        String key = StaffService.normalizeEmail(request.email());
        loginAttemptGuard.assertNotBlocked(key);
        Optional<User> found = userRepository.findByEmail(key).filter(User::isActive);
        boolean passwordOk = passwordEncoder.matches(request.password(), found.map(User::getPasswordHash).orElseGet(this::dummyHash));
        if (found.isEmpty() || !passwordOk) {
            loginAttemptGuard.registerFailure(key);
            log.info("Login failed: {} clientIp={}", found.isEmpty() ? "unknown account" : "wrong password", client.ipAddress());
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        loginAttemptGuard.reset(key);
        User user = found.get();
        if (emailVerificationService.appliesTo(user.getRole()) && !user.isEmailVerified()) {
            throw new ApiException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        return authenticated(user, refreshTokenService.startSession(user, client));
    }

    private String dummyHash() {
        String hash = dummyHash;
        if (hash == null) {
            hash = passwordEncoder.encode(UUID.randomUUID().toString());
            dummyHash = hash;
        }
        return hash;
    }

    /** Not transactional on purpose: reuse detection inside {@code rotate} must commit even when refresh fails. */
    public AuthResponse refresh(RefreshTokenRequest request, ClientInfo client) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(request.refreshToken(), client);
        return authenticated(rotation.user(), rotation.next());
    }

    public void logout(RefreshTokenRequest request) {
        refreshTokenService.revoke(request.refreshToken());
    }

    /** Signs out every device and hands the calling device a fresh session. */
    @Transactional
    public AuthResponse changePassword(AuthUser authUser, ChangePasswordRequest request, ClientInfo client) {
        User user = userRepository.findById(authUser.id())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_REQUIRED));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenService.revokeAllExcept(user.getId(), null, RevokeReason.PASSWORD_CHANGED);
        return authenticated(user, refreshTokenService.startSession(user, client));
    }

    private AuthResponse authenticated(User user, RefreshTokenService.IssuedRefreshToken refreshToken) {
        JwtService.IssuedToken token = jwtService.issue(
                new AuthUser(user.getId(), user.getEmail(), user.getRole(), refreshToken.sessionId()));
        return new AuthResponse(token.value(), TOKEN_TYPE, token.expiresAt(), refreshToken.value(), UserResponse.from(user));
    }
}
