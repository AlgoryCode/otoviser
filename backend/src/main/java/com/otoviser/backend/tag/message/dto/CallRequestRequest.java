package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CallRequestRequest(
        @Size(max = 60, message = "{validation.sender-name.size}")
        String senderName,

        @NotBlank(message = "{validation.callback-phone.required}")
        @Pattern(regexp = "^\\+?[0-9 ]{10,16}$", message = "{validation.phone.invalid}")
        String callbackPhone,

        @Size(max = 200, message = "{validation.note.size}")
        String note
) {
}
