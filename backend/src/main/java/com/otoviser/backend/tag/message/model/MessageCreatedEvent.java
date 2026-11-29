package com.otoviser.backend.tag.message.model;

import com.otoviser.backend.tag.message.dto.MessageResponse;

public record MessageCreatedEvent(Long ownerId, MessageResponse message) {

    /** Call requests and damage reports still reach the owner during quiet hours; plain messages wait. */
    public boolean isUrgent() {
        return message.type() != MessageType.MESSAGE;
    }
}
