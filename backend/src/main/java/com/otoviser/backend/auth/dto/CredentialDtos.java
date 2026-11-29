package com.otoviser.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Requests and answers of e-mail verification, code-based password change and the device list. */
public final class CredentialDtos {

    private CredentialDtos() {
    }

    public record VerifyCodeRequest(@NotBlank @Pattern(regexp = "\\d{6}", message = "{validation.code6}") String code) {
    }

    public record ResendByEmailRequest(@NotBlank @Email String email) {
    }

    public record VerifyByEmailRequest(
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "{validation.code6}") String code
    ) {
    }

    public record ConfirmPasswordChangeRequest(
            @NotBlank @Pattern(regexp = "\\d{6}", message = "{validation.code6}") String code,
            @NotBlank @Size(min = 8, max = 72) String newPassword,
            @NotBlank String confirmPassword
    ) {
    }

    /** One signed-in device. {@code current}: the device making this request. */
    public record SessionResponse(
            String id,
            String device,
            String deviceType,
            String ipAddress,
            Instant lastActiveAt,
            boolean current
    ) {
    }

    public record RevokedSessionsResponse(int revoked) {
    }
}
