package com.otoviser.backend.tag.live.model;

/** What apps and QR pages send over their socket. The owner names the conversation with {@code messageId}; the visitor's socket is already bound to one. */
public record ClientFrame(LiveEventType type, Long messageId) {
}
