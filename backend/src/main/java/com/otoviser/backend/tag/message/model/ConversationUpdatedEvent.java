package com.otoviser.backend.tag.message.model;

import com.otoviser.backend.tag.message.dto.MessageResponse;
import com.otoviser.backend.tag.message.dto.ReplyResponse;

/** A new chat entry, or the visitor opening the conversation when {@code reply} is {@code null}. */
public record ConversationUpdatedEvent(Long ownerId, String conversationToken, MessageResponse message, ReplyResponse reply) {
}
