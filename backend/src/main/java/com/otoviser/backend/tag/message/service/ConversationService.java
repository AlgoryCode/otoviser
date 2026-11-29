package com.otoviser.backend.tag.message.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.tag.message.dto.ConversationResponse;
import com.otoviser.backend.tag.message.dto.MessageResponse;
import com.otoviser.backend.tag.message.dto.ReplyResponse;
import com.otoviser.backend.tag.message.model.ConversationRef;
import com.otoviser.backend.tag.message.model.ConversationUpdatedEvent;
import com.otoviser.backend.tag.message.model.Message;
import com.otoviser.backend.tag.message.model.MessageReply;
import com.otoviser.backend.tag.message.model.MessageType;
import com.otoviser.backend.tag.message.model.ReplyAuthor;
import com.otoviser.backend.tag.message.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Live chat between the owner and the visitor who scanned the QR code. The visitor is identified only by the
 * conversation token they received with their first message; unknown tokens behave like an empty chat, so a
 * blocked sender cannot tell their messages are dropped.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConversationService {

    private final MessageRepository messageRepository;
    private final MessageModerator moderator;
    private final BlockedPhoneService blockedPhoneService;
    private final ApplicationEventPublisher eventPublisher;

    public ConversationResponse conversation(String conversationToken) {
        return messageRepository.findByConversationToken(conversationToken)
                .map(ConversationResponse::from)
                .orElse(ConversationResponse.EMPTY);
    }

    @Transactional
    public MessageResponse ownerReply(Long ownerId, Long messageId, String content) {
        Message message = messageRepository.findByIdAndVehicleOwnerId(messageId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("message"));
        message.setRead(true);
        return addReply(message, ReplyAuthor.OWNER, content);
    }

    @Transactional
    public ReplyResponse visitorReply(String conversationToken, String content) {
        moderator.check(content);
        Optional<Message> found = messageRepository.findByConversationToken(conversationToken);
        if (found.isEmpty()) {
            return new ReplyResponse(null, ReplyAuthor.VISITOR, content.trim(), Instant.now());
        }
        Message message = found.get();
        if (message.getVehicle().isPausedAt(Instant.now())) {
            throw new ApiException(ErrorCode.VEHICLE_PAUSED);
        }
        message.setRead(false);
        message.setArchived(false);
        MessageResponse response = addReply(message, ReplyAuthor.VISITOR, content);
        return response.replies().getLast();
    }

    @Transactional
    public void markSeenByVisitor(String conversationToken) {
        messageRepository.findByConversationToken(conversationToken).ifPresent(message -> {
            message.setVisitorSeenAt(Instant.now());
            publish(message, null);
        });
    }

    public Optional<ConversationRef> byToken(String conversationToken) {
        return messageRepository.findRefByConversationToken(conversationToken);
    }

    public Optional<ConversationRef> owned(Long ownerId, Long messageId) {
        return messageRepository.findOwnedRef(messageId, ownerId);
    }

    private MessageResponse addReply(Message message, ReplyAuthor author, String content) {
        MessageReply reply = message.addReply(author, content.trim());
        messageRepository.flush();
        return publish(message, ReplyResponse.from(reply));
    }

    private MessageResponse publish(Message message, ReplyResponse reply) {
        Long ownerId = message.getVehicle().getOwner().getId();
        MessageResponse response = MessageResponse.from(message,
                blockedPhoneService.isBlocked(ownerId, message.getSenderPhone()));
        eventPublisher.publishEvent(new ConversationUpdatedEvent(ownerId, message.getConversationToken(), response, reply));
        return response;
    }
}
