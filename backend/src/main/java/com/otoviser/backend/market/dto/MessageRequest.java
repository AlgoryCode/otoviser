package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MessageRequest(
        @NotBlank(message = "{validation.message.required}")
        @Size(max = 1000, message = "{validation.note.size}")
        String body
) {
}
