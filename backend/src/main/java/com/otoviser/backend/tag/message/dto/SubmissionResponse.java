package com.otoviser.backend.tag.message.dto;

/** Returned to the visitor; the token lets the QR page fetch the owner's replies later. */
public record SubmissionResponse(String conversationToken) {
}
