package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.ServiceCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record QuoteRequestBody(
        @NotNull(message = "{validation.category.required}")
        ServiceCategory category,

        @NotBlank(message = "{validation.city.required}")
        @Size(max = 60, message = "{validation.city.size}")
        String city,

        @NotBlank(message = "{validation.plate.required}")
        @Size(max = 16, message = "{validation.plate.size}")
        String plate,

        @Size(max = 100, message = "{validation.vehicle-info.size}")
        String vehicle,

        @NotBlank(message = "{validation.fault.required}")
        @Size(min = 10, max = 1000, message = "{validation.fault.size}")
        String description
) {
}
