package com.otoviser.backend.auth.controller;

import com.otoviser.backend.auth.dto.AuthResponse;
import com.otoviser.backend.auth.dto.ChangePasswordRequest;
import com.otoviser.backend.auth.dto.CredentialDtos;
import com.otoviser.backend.auth.model.RevokeReason;
import com.otoviser.backend.auth.service.EmailVerificationService;
import com.otoviser.backend.auth.service.PasswordChangeService;
import com.otoviser.backend.auth.service.RefreshTokenService;
import com.otoviser.backend.auth.web.ClientInfo;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import com.otoviser.backend.auth.dto.DeleteAccountRequest;
import com.otoviser.backend.auth.service.AccountDeletionService;
import com.otoviser.backend.auth.dto.LoginRequest;
import com.otoviser.backend.auth.dto.RefreshTokenRequest;
import com.otoviser.backend.auth.dto.RegisterRequest;
import com.otoviser.backend.auth.dto.SetupStatusResponse;
import com.otoviser.backend.auth.service.AuthService;
import com.otoviser.backend.market.dto.CustomerRegisterRequest;
import com.otoviser.backend.market.dto.ProviderRegisterRequest;
import com.otoviser.backend.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AccountDeletionService accountDeletionService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordChangeService passwordChangeService;
    private final RefreshTokenService refreshTokenService;

    @GetMapping("/setup-status")
    public SetupStatusResponse setupStatus() {
        return new SetupStatusResponse(authService.setupRequired());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        return authService.register(request, ClientInfo.from(http));
    }

    @PostMapping("/register/customer")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerCustomer(@Valid @RequestBody CustomerRegisterRequest request, HttpServletRequest http) {
        return authService.registerCustomer(request, ClientInfo.from(http));
    }

    @PostMapping("/register/provider")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerProvider(@Valid @RequestBody ProviderRegisterRequest request, HttpServletRequest http) {
        return authService.registerProvider(request, ClientInfo.from(http));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, ClientInfo.from(http));
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest http) {
        return authService.refresh(request, ClientInfo.from(http));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
    }

    @PutMapping("/password")
    public AuthResponse changePassword(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ChangePasswordRequest request,
                                       HttpServletRequest http) {
        return authService.changePassword(user, request, ClientInfo.from(http));
    }

    // --- E-mail verification (businesses) -------------------------------------------------------------------

    @GetMapping("/email-verification/status")
    public EmailVerificationService.Status emailVerificationStatus(@AuthenticationPrincipal AuthUser user) {
        return emailVerificationService.status(user.id());
    }

    @PostMapping("/email-verification/request-code")
    public EmailVerificationService.Status requestEmailVerificationCode(@AuthenticationPrincipal AuthUser user) {
        return emailVerificationService.request(user.id());
    }

    @PostMapping("/email-verification/confirm")
    public EmailVerificationService.Status confirmEmail(@AuthenticationPrincipal AuthUser user,
                                                        @Valid @RequestBody CredentialDtos.VerifyCodeRequest request) {
        return emailVerificationService.verify(user.id(), request.code());
    }

    /** Public: "kodu tekrar gönder" after a sign-in answered EMAIL_NOT_VERIFIED. Same answer for unknown e-mails. */
    @PostMapping("/email-verification/resend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendEmailVerification(@Valid @RequestBody CredentialDtos.ResendByEmailRequest request) {
        emailVerificationService.resend(request.email());
    }

    /** Public: verify from the sign-in screen; the app signs in again afterwards. */
    @PostMapping("/email-verification/verify")
    public EmailVerificationService.Status verifyEmailByAddress(@Valid @RequestBody CredentialDtos.VerifyByEmailRequest request) {
        return emailVerificationService.verifyByEmail(request.email(), request.code());
    }

    // --- Password change with an e-mailed code ---------------------------------------------------------------

    @PostMapping("/password-change/request-code")
    public PasswordChangeService.CodeResponse requestPasswordChangeCode(@AuthenticationPrincipal AuthUser user) {
        return passwordChangeService.request(user.id());
    }

    /** This device stays signed in; every other one is closed. */
    @PostMapping("/password-change/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPasswordChange(@AuthenticationPrincipal AuthUser user,
                                      @Valid @RequestBody CredentialDtos.ConfirmPasswordChangeRequest request) {
        passwordChangeService.confirm(user.id(), user.sessionId(), request.code(), request.newPassword(), request.confirmPassword());
    }

    // --- Signed-in devices -----------------------------------------------------------------------------------

    @GetMapping("/sessions")
    public List<CredentialDtos.SessionResponse> sessions(@AuthenticationPrincipal AuthUser user) {
        return refreshTokenService.openSessions(user.id()).stream()
                .map(token -> new CredentialDtos.SessionResponse(token.getSessionId(), token.getDevice(), token.getDeviceType(),
                        token.getIpAddress(), token.getCreatedAt(), token.getSessionId().equals(user.sessionId())))
                .toList();
    }

    /** "Diğer cihazlardan çıkış yap": keeps this session, closes every other one of the account. */
    @PostMapping("/sessions/revoke-others")
    public CredentialDtos.RevokedSessionsResponse revokeOtherSessions(@AuthenticationPrincipal AuthUser user) {
        return new CredentialDtos.RevokedSessionsResponse(
                refreshTokenService.revokeAllExcept(user.id(), user.sessionId(), RevokeReason.REVOKED));
    }

    /** "Hesabımı sil": OtoViser customers and providers delete their own account; the session ends with it. */
    @PostMapping("/account/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DeleteAccountRequest request) {
        accountDeletionService.delete(user.id(), request.password());
    }
}
