package com.otoviser.backend.tag.message.model;

/** Just enough of a conversation to route live chat events between the owner and the visitor. */
public record ConversationRef(Long messageId, Long ownerId, String conversationToken) {
}
