package com.otoviser.backend.tag.message.dto;

import jakarta.validation.constraints.NotNull;

public record ArchiveRequest(@NotNull(message = "{validation.archived.required}") Boolean archived) {
}
