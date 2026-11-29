package com.otoviser.backend.tag.message.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.tag.util.PhoneNumbers;
import com.otoviser.backend.tag.message.dto.CallRequestRequest;
import com.otoviser.backend.tag.message.dto.DamageReportRequest;
import com.otoviser.backend.tag.message.dto.InboxFilter;
import com.otoviser.backend.tag.message.dto.MessageResponse;
import com.otoviser.backend.tag.message.dto.SendMessageRequest;
import com.otoviser.backend.tag.message.dto.SubmissionResponse;
import com.otoviser.backend.tag.message.dto.UnreadCountResponse;
import com.otoviser.backend.tag.message.model.CallStatus;
import com.otoviser.backend.tag.message.model.Message;
import com.otoviser.backend.tag.message.model.MessageCreatedEvent;
import com.otoviser.backend.tag.message.model.MessageType;
import com.otoviser.backend.tag.message.model.OwnerSeenEvent;
import com.otoviser.backend.tag.message.repository.MessageRepository;
import com.otoviser.backend.tag.message.repository.MessageSpecifications;
import com.otoviser.backend.tag.vehicle.PhotoFile;
import com.otoviser.backend.tag.vehicle.TagPhotoStore;
import com.otoviser.backend.market.model.CustomerVehicle;
import com.otoviser.backend.tag.vehicle.TagVehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MessageService {

    private final MessageRepository messageRepository;
    private final TagVehicleService vehicleService;
    private final MessageModerator moderator;
    private final BlockedPhoneService blockedPhoneService;
    private final TagPhotoStore photoStorage;
    private final ApplicationEventPublisher eventPublisher;

    public Page<MessageResponse> inbox(Long ownerId, InboxFilter filter, Pageable pageable) {
        Set<String> blockedPhones = blockedPhoneService.blockedPhones(ownerId);
        return messageRepository.findAll(MessageSpecifications.inbox(ownerId, filter), pageable)
                .map(message -> MessageResponse.from(message, isFrom(message, blockedPhones)));
    }

    /** Every message of the owner, archived ones included, for the personal data export. */
    public List<MessageResponse> all(Long ownerId) {
        Set<String> blockedPhones = blockedPhoneService.blockedPhones(ownerId);
        return messageRepository.findAllByVehicleOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(message -> MessageResponse.from(message, isFrom(message, blockedPhones)))
                .toList();
    }

    public MessageResponse get(Long ownerId, Long messageId) {
        return toResponse(ownerId, getOwned(ownerId, messageId));
    }

    public UnreadCountResponse unreadCount(Long ownerId) {
        return new UnreadCountResponse(messageRepository.countByVehicleOwnerIdAndReadFalseAndArchivedFalse(ownerId));
    }

    public long unreadCountForVehicle(Long vehicleId) {
        return messageRepository.countByVehicleIdAndReadFalseAndArchivedFalse(vehicleId);
    }

    public List<Instant> contactTimesSince(Long vehicleId, Instant since) {
        return messageRepository.findCreatedAtSince(vehicleId, since);
    }

    @Transactional
    public MessageResponse markAsRead(Long ownerId, Long messageId) {
        Message message = getOwned(ownerId, messageId);
        markRead(message);
        return toResponse(ownerId, message);
    }

    @Transactional
    public MessageResponse setArchived(Long ownerId, Long messageId, boolean archived) {
        Message message = getOwned(ownerId, messageId);
        message.setArchived(archived);
        markRead(message);
        return toResponse(ownerId, message);
    }

    @Transactional
    public void delete(Long ownerId, Long messageId) {
        Message message = getOwned(ownerId, messageId);
        messageRepository.delete(message);
        if (message.getPhotoPath() != null) {
            photoStorage.deleteAfterCommit(message.getPhotoPath());
        }
    }

    public PhotoFile photo(Long ownerId, Long messageId) {
        Message message = getOwned(ownerId, messageId);
        if (message.getPhotoPath() == null) {
            throw new ResourceNotFoundException("photo");
        }
        return photoStorage.read(message.getPhotoPath());
    }

    @Transactional
    public SubmissionResponse sendMessage(String qrToken, SendMessageRequest request) {
        moderator.check(request.senderName(), request.content());
        CustomerVehicle vehicle = reachableVehicle(qrToken);
        return save(Message.builder()
                .vehicle(vehicle)
                .type(MessageType.MESSAGE)
                .senderName(trimToNull(request.senderName()))
                .senderPhone(trimToNull(request.senderPhone()))
                .content(request.content().trim()));
    }

    @Transactional
    public SubmissionResponse requestCall(String qrToken, CallRequestRequest request) {
        CustomerVehicle vehicle = reachableVehicle(qrToken);
        if (!vehicle.isAcceptsCalls()) {
            throw new ApiException(ErrorCode.CALLS_NOT_ACCEPTED);
        }
        moderator.check(request.senderName(), request.note());
        return save(Message.builder()
                .vehicle(vehicle)
                .type(MessageType.CALL_REQUEST)
                .senderName(trimToNull(request.senderName()))
                .senderPhone(request.callbackPhone().trim())
                .content(trimToNull(request.note())));
    }

    @Transactional
    public SubmissionResponse reportDamage(String qrToken, DamageReportRequest request, byte[] photo) {
        moderator.check(request.senderName(), request.note());
        CustomerVehicle vehicle = reachableVehicle(qrToken);
        Long ownerId = vehicle.getOwner().getId();
        if (blockedPhoneService.isBlocked(ownerId, request.senderPhone())) {
            return droppedSubmission();
        }
        return save(Message.builder()
                .vehicle(vehicle)
                .type(MessageType.DAMAGE_REPORT)
                .senderName(trimToNull(request.senderName()))
                .senderPhone(trimToNull(request.senderPhone()))
                .content(trimToNull(request.note()))
                .photoPath(photoStorage.store(ownerId, vehicle.getId(), photo)));
    }

    /** Messages from blocked numbers are dropped silently so the sender cannot tell they were blocked. */
    private SubmissionResponse save(Message.MessageBuilder builder) {
        Message message = builder.conversationToken(UUID.randomUUID().toString()).build();
        Long ownerId = message.getVehicle().getOwner().getId();
        if (blockedPhoneService.isBlocked(ownerId, message.getSenderPhone())) {
            return droppedSubmission();
        }
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new MessageCreatedEvent(ownerId, MessageResponse.from(saved, false)));
        return new SubmissionResponse(saved.getConversationToken());
    }

    private void markRead(Message message) {
        if (!message.isRead()) {
            message.setRead(true);
            if (message.getVehicle().isReadReceipts()) {
                eventPublisher.publishEvent(new OwnerSeenEvent(message.getConversationToken()));
            }
        }
    }

    private CustomerVehicle reachableVehicle(String qrToken) {
        CustomerVehicle vehicle = vehicleService.getByQrToken(qrToken);
        if (vehicle.isPausedAt(Instant.now())) {
            throw new ApiException(ErrorCode.VEHICLE_PAUSED);
        }
        return vehicle;
    }

    private Message getOwned(Long ownerId, Long messageId) {
        return messageRepository.findByIdAndVehicleOwnerId(messageId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("message"));
    }

    private MessageResponse toResponse(Long ownerId, Message message) {
        return MessageResponse.from(message, blockedPhoneService.isBlocked(ownerId, message.getSenderPhone()));
    }

    private static SubmissionResponse droppedSubmission() {
        return new SubmissionResponse(UUID.randomUUID().toString());
    }

    private static boolean isFrom(Message message, Set<String> phones) {
        return message.getSenderPhone() != null && phones.contains(PhoneNumbers.normalize(message.getSenderPhone()));
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
