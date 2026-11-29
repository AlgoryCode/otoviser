package com.otoviser.backend.support.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.service.NotificationService;
import com.otoviser.backend.support.dto.SupportDtos.AdminTicket;
import com.otoviser.backend.support.dto.SupportDtos.Ticket;
import com.otoviser.backend.support.dto.SupportDtos.TicketBody;
import com.otoviser.backend.support.model.SupportStatus;
import com.otoviser.backend.support.model.SupportTicket;
import com.otoviser.backend.support.repository.SupportTicketRepository;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** "Sorun bildir": users write to the OtoViser team, the team answers from the admin panel. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupportService {

    /** At most this many tickets per user an hour, so the form cannot flood the inbox. */
    static final int HOURLY_LIMIT = 5;

    private final SupportTicketRepository tickets;
    private final UserRepository users;
    private final NotificationService notifications;

    @Transactional
    public Ticket create(Long userId, TicketBody body) {
        if (tickets.countByUserIdAndCreatedAtAfter(userId, Instant.now().minus(Duration.ofHours(1))) >= HOURLY_LIMIT) {
            throw new ApiException(ErrorCode.SUPPORT_LIMIT_REACHED);
        }
        SupportTicket ticket = tickets.save(SupportTicket.builder()
                .user(users.getReferenceById(userId))
                .topic(body.topic())
                .message(body.message().trim())
                .platform(body.platform())
                .appVersion(body.appVersion())
                .status(SupportStatus.OPEN)
                .build());
        return Ticket.from(ticket);
    }

    public List<Ticket> mine(Long userId) {
        return tickets.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream().map(Ticket::from).toList();
    }

    public List<AdminTicket> forAdmin(SupportStatus status) {
        return (status == null ? tickets.findTop200ByOrderByCreatedAtDesc() : tickets.findTop200ByStatusOrderByCreatedAtDesc(status))
                .stream().map(AdminTicket::from).toList();
    }

    public long openCount() {
        return tickets.countByStatus(SupportStatus.OPEN);
    }

    /** Closes the ticket with the team's answer and tells the user. */
    @Transactional
    public AdminTicket resolve(Long id, String answer) {
        SupportTicket ticket = tickets.findById(id).orElseThrow(() -> new ResourceNotFoundException("support"));
        ticket.setStatus(SupportStatus.RESOLVED);
        ticket.setAdminNote(answer.trim());
        ticket.setResolvedAt(Instant.now());
        if (ticket.getUser() != null && ticket.getUser().getDeletedAt() == null) {
            notifications.notify(ticket.getUser().getId(), NotificationType.ADMIN_NOTICE, "Bildiriminiz yanıtlandı",
                    answer.trim(), null);
        }
        return AdminTicket.from(ticket);
    }
}
