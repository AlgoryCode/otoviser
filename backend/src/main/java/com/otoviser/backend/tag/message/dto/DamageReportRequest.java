package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Text parts of a damage report; the photo travels as the multipart {@code photo} field. */
public record DamageReportRequest(
        @Size(max = 60, message = "{validation.sender-name.size}")
        String senderName,

        @Pattern(regexp = "^$|^\\+?[0-9 ]{10,16}$", message = "{validation.phone.invalid}")
        String senderPhone,

        @Size(max = 500, message = "{validation.content.size}")
        String note
) {
}
