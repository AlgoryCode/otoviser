package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull(message = "{validation.rating.range}")
        @Min(value = 1, message = "{validation.rating.range}")
        @Max(value = 5, message = "{validation.rating.range}")
        Integer rating,

        @Size(max = 1000, message = "{validation.note.size}")
        String comment
) {
}
