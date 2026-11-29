package com.otoviser.backend.tag.message.dto;

import com.otoviser.backend.tag.message.model.Message;
import com.otoviser.backend.tag.message.model.MessageType;

import java.time.Instant;
import java.util.List;

/** What the visitor sees on the QR page: their first message, the chat after it and whether the owner read it. */
public record ConversationResponse(
        MessageType type,
        String content,
        Instant createdAt,
        boolean ownerSeen,
        List<ReplyResponse> replies,
        /** Off: the page shows "delivered" only, never "seen". */
        boolean readReceipts
) {

    public static final ConversationResponse EMPTY = new ConversationResponse(null, null, null, false, List.of(), false);

    public static ConversationResponse from(Message message) {
        return new ConversationResponse(
                message.getType(),
                message.getContent(),
                message.getCreatedAt(),
                // With read receipts off the visitor never learns the owner read it.
                message.isRead() && message.getVehicle().isReadReceipts(),
                message.getReplies().stream().map(ReplyResponse::from).toList(),
                message.getVehicle().isReadReceipts());
    }
}
