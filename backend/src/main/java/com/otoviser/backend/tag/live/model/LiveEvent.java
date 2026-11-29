package com.otoviser.backend.tag.live.model;

import com.otoviser.backend.tag.message.dto.MessageResponse;
import com.otoviser.backend.tag.message.dto.ReplyResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Envelope for everything pushed over the owner and visitor sockets. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LiveEvent(
        LiveEventType type,
        Long messageId,
        MessageResponse message,
        ReplyResponse reply
) {

    public static LiveEvent messageCreated(MessageResponse message) {
        return new LiveEvent(LiveEventType.MESSAGE_CREATED, message.id(), message, null);
    }

    /** {@code reply} is the new chat entry, or {@code null} when only the seen state changed. */
    public static LiveEvent conversationUpdated(MessageResponse message, ReplyResponse reply) {
        return new LiveEvent(LiveEventType.CONVERSATION_UPDATED, message.id(), message, reply);
    }

    public static LiveEvent reply(ReplyResponse reply) {
        return new LiveEvent(LiveEventType.REPLY, null, null, reply);
    }

    public static LiveEvent seen() {
        return new LiveEvent(LiveEventType.SEEN, null, null, null);
    }

    public static LiveEvent typing(Long messageId) {
        return new LiveEvent(LiveEventType.TYPING, messageId, null, null);
    }
}
