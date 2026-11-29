package com.otoviser.backend.tag.message.model;

/** The owner read the conversation; the visitor's QR page shows it as seen. */
public record OwnerSeenEvent(String conversationToken) {
}
