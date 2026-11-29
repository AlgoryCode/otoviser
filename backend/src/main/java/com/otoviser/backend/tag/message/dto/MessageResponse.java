package com.otoviser.backend.tag.message.dto;

import com.otoviser.backend.tag.message.model.CallStatus;
import com.otoviser.backend.tag.message.model.Message;
import com.otoviser.backend.tag.message.model.MessageType;

import java.time.Instant;
import java.util.List;

public record MessageResponse(
        Long id,
        MessageType type,
        Long vehicleId,
        String vehiclePlate,
        String senderName,
        String senderPhone,
        String content,
        boolean read,
        boolean archived,
        boolean senderBlocked,
        boolean hasPhoto,
        CallStatus callStatus,
        Integer callDurationSeconds,
        List<ReplyResponse> replies,
        Instant visitorSeenAt,
        /** The car's "okundu bilgisi" setting; off means no "seen" either way. */
        boolean readReceipts,
        Instant lastActivityAt,
        Instant createdAt
) {

    public static MessageResponse from(Message message, boolean senderBlocked) {
        return new MessageResponse(
                message.getId(),
                message.getType(),
                message.getVehicle().getId(),
                message.getVehicle().getPlate(),
                message.getSenderName(),
                message.getSenderPhone(),
                message.getContent(),
                message.isRead(),
                message.isArchived(),
                senderBlocked,
                message.getPhotoPath() != null,
                message.getCallStatus(),
                message.getCallDurationSeconds(),
                message.getReplies().stream().map(ReplyResponse::from).toList(),
                // Read receipts off: the owner does not see the visitor's "seen" either.
                message.getVehicle().isReadReceipts() ? message.getVisitorSeenAt() : null,
                message.getVehicle().isReadReceipts(),
                message.getLastActivityAt(),
                message.getCreatedAt()
        );
    }
}
