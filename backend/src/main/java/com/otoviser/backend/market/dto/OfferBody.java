package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** @param max {@code null} for a fixed price */
public record OfferBody(
        @NotNull(message = "{validation.amount.required}")
        @Positive(message = "{validation.amount.positive}")
        @Max(value = 10_000_000, message = "{validation.amount.positive}")
        Integer min,

        @Positive(message = "{validation.amount.positive}")
        @Max(value = 10_000_000, message = "{validation.amount.positive}")
        Integer max,

        @Size(max = 500, message = "{validation.note.size}")
        String note
) {
}
