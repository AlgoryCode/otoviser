package com.otoviser.backend.tag.message.dto;

import com.otoviser.backend.tag.message.model.MessageType;

/** Inbox query; every field is optional except {@code archived}, which defaults to the active inbox. */
public record InboxFilter(Long vehicleId, MessageType type, boolean unreadOnly, boolean archived) {
}
