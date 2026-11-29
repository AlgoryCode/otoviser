package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.Notification;
import com.otoviser.backend.market.model.NotificationType;

import java.time.Instant;

public record NotificationResponse(Long id, NotificationType type, String title, String body, Long bookingId, boolean read,
                                   Instant createdAt, Long campaignId) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getBookingId(), n.isRead(), n.getCreatedAt(),
                n.getCampaignId());
    }
}
