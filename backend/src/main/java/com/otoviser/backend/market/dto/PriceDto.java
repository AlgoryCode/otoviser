package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.ServiceCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** @param max {@code null} for a fixed price */
public record PriceDto(
        @NotNull(message = "{validation.category.required}")
        ServiceCategory category,

        @NotNull(message = "{validation.amount.required}")
        @PositiveOrZero(message = "{validation.amount.negative}")
        @Max(value = 10_000_000, message = "{validation.amount.positive}")
        Integer min,

        @PositiveOrZero(message = "{validation.amount.negative}")
        @Max(value = 10_000_000, message = "{validation.amount.positive}")
        Integer max
) {
}
