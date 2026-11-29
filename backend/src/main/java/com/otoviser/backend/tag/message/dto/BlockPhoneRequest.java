package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.NotNull;

/** Blocks the sender of the given message; owners never type a visitor's number themselves. */
public record BlockPhoneRequest(@NotNull(message = "{validation.message-id.required}") Long messageId) {
}
