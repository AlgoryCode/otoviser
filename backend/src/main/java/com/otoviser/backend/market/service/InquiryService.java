package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.dto.ConversationResponse;
import com.otoviser.backend.market.dto.MessageResponse;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Inquiry;
import com.otoviser.backend.market.model.InquiryMessage;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.repository.InquiryMessageRepository;
import com.otoviser.backend.market.repository.InquiryRepository;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * "Soru sor": a customer asks a business something before booking (price, a part, opening hours). One thread per
 * customer and business, shown in both sides' Messages tab next to the booking conversations.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InquiryService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final InquiryRepository inquiries;
    private final InquiryMessageRepository messages;
    private final BusinessService businessService;
    private final UserRepository users;
    private final NotificationService notifications;

    /** The customer's thread with this business, created on first use. */
    @Transactional
    public Opened open(Long customerId, Long businessId) {
        Business business = businessService.getActive(businessId);
        Inquiry inquiry = inquiries.findByCustomerIdAndBusinessId(customerId, businessId)
                .orElseGet(() -> inquiries.save(Inquiry.builder()
                        .customer(users.getReferenceById(customerId))
                        .business(business)
                        .build()));
        return new Opened(inquiry.getId(), business.getId(), business.getName());
    }

    /** Both sides read the thread; reading marks it read for the caller. */
    @Transactional
    public List<MessageResponse> messages(Long userId, Long inquiryId) {
        Inquiry inquiry = participating(userId, inquiryId);
        List<InquiryMessage> list = messages.findAllByInquiryIdOrderByCreatedAtAsc(inquiryId);
        if (!list.isEmpty()) {
            markRead(inquiry, userId, list.getLast().getCreatedAt());
        }
        return list.stream()
                .map(m -> new MessageResponse(m.getId(), m.getBody(), m.getSenderId().equals(userId), m.getCreatedAt()))
                .toList();
    }

    @Transactional
    public MessageResponse send(Long userId, Long inquiryId, String body) {
        Inquiry inquiry = participating(userId, inquiryId);
        InquiryMessage message = messages.saveAndFlush(InquiryMessage.builder()
                .inquiryId(inquiryId).senderId(userId).body(body.trim()).build());
        inquiry.setLastMessageAt(message.getCreatedAt());
        markRead(inquiry, userId, message.getCreatedAt());
        boolean fromCustomer = isCustomer(inquiry, userId);
        Long recipient = fromCustomer ? inquiry.getBusiness().getOwner().getId() : inquiry.getCustomer().getId();
        String sender = fromCustomer ? inquiry.getCustomer().getFullName() : inquiry.getBusiness().getName();
        notifications.notify(recipient, NotificationType.NEW_MESSAGE, "Yeni soru · " + sender, body.trim(), null);
        return new MessageResponse(message.getId(), message.getBody(), true, message.getCreatedAt());
    }

    /** The user's threads as Messages-tab rows; with {@code query} only those whose other side or a message matches. */
    public List<ConversationResponse> conversations(Long userId, String query) {
        List<Inquiry> list = inquiries.findActiveForUser(userId);
        if (list.isEmpty()) {
            return List.of();
        }
        String text = StringUtils.hasText(query) ? query.trim().toLowerCase(TURKISH) : null;
        Map<Long, InquiryMessage> last = new HashMap<>();
        Map<Long, String> matches = new HashMap<>();
        for (InquiryMessage m : messages.findAllByInquiryIdInOrderByCreatedAtDesc(list.stream().map(Inquiry::getId).toList())) {
            last.putIfAbsent(m.getInquiryId(), m);
            if (text != null && !matches.containsKey(m.getInquiryId()) && m.getBody().toLowerCase(TURKISH).contains(text)) {
                matches.put(m.getInquiryId(), BookingService.snippet(m.getBody(), text));
            }
        }
        return list.stream()
                .filter(inquiry -> last.containsKey(inquiry.getId()))
                .map(inquiry -> {
                    boolean customer = isCustomer(inquiry, userId);
                    Business business = inquiry.getBusiness();
                    InquiryMessage message = last.get(inquiry.getId());
                    return new ConversationResponse(null,
                            customer ? business.getName() : inquiry.getCustomer().getFullName(),
                            business.getId(), photoVersion(business), null, null, null, null, null,
                            message.getBody(), message.getSenderId().equals(userId), message.getCreatedAt(),
                            unread(inquiry, userId), matches.get(inquiry.getId()), inquiry.getId());
                })
                .filter(c -> text == null || c.match() != null || c.counterpart().toLowerCase(TURKISH).contains(text))
                .toList();
    }

    public long unreadMessages(Long userId) {
        return inquiries.findActiveForUser(userId).stream().mapToLong(inquiry -> unread(inquiry, userId)).sum();
    }

    private long unread(Inquiry inquiry, Long userId) {
        Instant readAt = isCustomer(inquiry, userId) ? inquiry.getCustomerReadAt() : inquiry.getOwnerReadAt();
        return messages.countUnread(inquiry.getId(), userId, readAt);
    }

    private void markRead(Inquiry inquiry, Long userId, Instant until) {
        if (isCustomer(inquiry, userId)) {
            if (inquiry.getCustomerReadAt() == null || inquiry.getCustomerReadAt().isBefore(until)) inquiry.setCustomerReadAt(until);
        } else if (inquiry.getOwnerReadAt() == null || inquiry.getOwnerReadAt().isBefore(until)) {
            inquiry.setOwnerReadAt(until);
        }
    }

    /** Only the customer and the business owner see a thread; for anyone else it does not exist. */
    private Inquiry participating(Long userId, Long inquiryId) {
        return inquiries.findById(inquiryId)
                .filter(i -> isCustomer(i, userId) || i.getBusiness().getOwner().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("conversation"));
    }

    private static boolean isCustomer(Inquiry inquiry, Long userId) {
        return inquiry.getCustomer().getId().equals(userId);
    }

    private static String photoVersion(Business business) {
        String key = business.getPhotoKey();
        return key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
    }

    /** @param inquiryId the thread to open in the Messages screen */
    public record Opened(Long inquiryId, Long businessId, String businessName) {
    }
}
