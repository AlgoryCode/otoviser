package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.BookingMessage;

import java.time.Instant;

/** @param mine sent by the caller, so the app can put it on the right */
public record MessageResponse(Long id, String body, boolean mine, Instant createdAt) {

    public static MessageResponse from(BookingMessage message, Long viewerId) {
        return new MessageResponse(message.getId(), message.getBody(), message.getSenderId().equals(viewerId), message.getCreatedAt());
    }
}
