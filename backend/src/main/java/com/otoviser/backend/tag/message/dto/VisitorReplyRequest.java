package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VisitorReplyRequest(
        @NotBlank(message = "{validation.content.required}")
        @Size(max = 500, message = "{validation.content.size}")
        String content
) {
}
