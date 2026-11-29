package com.otoviser.backend.auth.dto;

import com.otoviser.backend.user.dto.UserResponse;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        String refreshToken,
        UserResponse user
) {
}
