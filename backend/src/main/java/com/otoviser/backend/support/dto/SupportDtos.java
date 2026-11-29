package com.otoviser.backend.support.dto;

import com.otoviser.backend.support.model.SupportStatus;
import com.otoviser.backend.support.model.SupportTicket;
import com.otoviser.backend.support.model.SupportTopic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class SupportDtos {

    private SupportDtos() {
    }

    public record TicketBody(
            @NotNull(message = "{validation.support-topic.required}") SupportTopic topic,
            @NotBlank(message = "{validation.support-message.required}")
            @Size(min = 10, max = 2000, message = "{validation.support-message.size}") String message,
            @Size(max = 20) String platform,
            @Size(max = 30) String appVersion
    ) {
    }

    /** The user's own view of a ticket. */
    public record Ticket(Long id, SupportTopic topic, String message, SupportStatus status, String answer, Instant createdAt,
                         Instant resolvedAt) {
        public static Ticket from(SupportTicket t) {
            return new Ticket(t.getId(), t.getTopic(), t.getMessage(), t.getStatus(), t.getAdminNote(), t.getCreatedAt(),
                    t.getResolvedAt());
        }
    }

    /** The admin panel's view, with who sent it. */
    public record AdminTicket(Long id, SupportTopic topic, String message, SupportStatus status, String adminNote,
                              String platform, String appVersion, Long userId, String userName, String userEmail,
                              String userRole, Instant createdAt, Instant resolvedAt) {
        public static AdminTicket from(SupportTicket t) {
            var u = t.getUser();
            return new AdminTicket(t.getId(), t.getTopic(), t.getMessage(), t.getStatus(), t.getAdminNote(), t.getPlatform(),
                    t.getAppVersion(), u == null ? null : u.getId(), u == null ? null : u.getFullName(),
                    u == null ? null : u.getEmail(), u == null ? null : u.getRole().name(), t.getCreatedAt(), t.getResolvedAt());
        }
    }

    /** The team's answer; the user is notified. */
    public record ResolveBody(@NotBlank(message = "{validation.support-answer.required}") @Size(max = 1000) String answer) {
    }
}
