package com.otoviser.backend.market.service;

import com.otoviser.backend.market.dto.NotificationResponse;
import com.otoviser.backend.market.model.Notification;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.repository.NotificationRepository;
import com.otoviser.backend.common.push.PushMessage;
import com.otoviser.backend.common.push.PushService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * In-app notifications, also pushed to the user's phones. Written in the caller's transaction, so they appear
 * exactly when the change commits.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository repository;
    private final ApplicationEventPublisher events;

    @Transactional
    public void notify(Long userId, NotificationType type, String title, String body, Long bookingId) {
        repository.save(Notification.builder()
                .userId(userId)
                .type(type)
                .title(truncate(title, 120))
                .body(truncate(body, 300))
                .bookingId(bookingId)
                .build());
        // Also to the phone, once this transaction commits (see PushService).
        events.publishEvent(new PushService.PushRequested(userId, new PushMessage(title, body, bookingId)));
    }

    /** A campaign announcement; tapping it opens the campaign. */
    @Transactional
    public void notifyCampaign(Long userId, String title, String body, Long campaignId) {
        repository.save(Notification.builder()
                .userId(userId)
                .type(NotificationType.CAMPAIGN)
                .title(truncate(title, 120))
                .body(truncate(body, 300))
                .campaignId(campaignId)
                .build());
        events.publishEvent(new PushService.PushRequested(userId, new PushMessage(title, body, null, campaignId)));
    }

    public List<NotificationResponse> list(Long userId) {
        return repository.findTop100ByUserIdOrderByCreatedAtDesc(userId).stream().map(NotificationResponse::from).toList();
    }

    public long unreadCount(Long userId) {
        return repository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId);
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
