package com.otoviser.backend.tag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Araç QR'ı settings, under {@code app.tag}.
 *
 * @param publicBaseUrl where the QR links point ({@code <publicBaseUrl>/t/<token>}); the phone camera opens it
 */
@Validated
@ConfigurationProperties(prefix = "app.tag")
public record TagProperties(
        @NotBlank String publicBaseUrl,
        @Valid @NotNull RateLimit rateLimit,
        @NotNull Moderation moderation,
        @Valid @NotNull Retention retention
) {

    /** Requests per minute one address may make to the public QR endpoints. */
    public record RateLimit(@Positive int publicRequestsPerMinute) {
    }

    /** Whole words refused in what scanners write. */
    public record Moderation(List<String> blockedWords) {
    }

    /** How long scanner messages and scan history are kept. */
    public record Retention(@NotNull Duration messages) {
    }
}
