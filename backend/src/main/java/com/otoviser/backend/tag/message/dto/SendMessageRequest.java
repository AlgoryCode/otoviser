package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @Size(max = 60, message = "{validation.sender-name.size}")
        String senderName,

        @Pattern(regexp = "^$|^\\+?[0-9 ]{10,16}$", message = "{validation.phone.invalid}")
        String senderPhone,

        @NotBlank(message = "{validation.content.required}")
        @Size(max = 500, message = "{validation.content.size}")
        String content
) {
}
