package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record VehicleRequest(
        @NotBlank(message = "{validation.plate.required}")
        @Size(max = 16, message = "{validation.plate.size}")
        String plate,

        @Size(max = 100, message = "{validation.vehicle-info.size}")
        String description,

        @PositiveOrZero(message = "{validation.mileage.range}")
        @Max(value = 3_000_000, message = "{validation.mileage.range}")
        Integer mileage,

        LocalDate inspectionDue,

        LocalDate lastMaintenanceDate,

        @PositiveOrZero(message = "{validation.mileage.range}")
        @Max(value = 3_000_000, message = "{validation.mileage.range}")
        Integer lastMaintenanceKm,

        /** Left out keeps 15.000 km. */
        @Min(value = 1000, message = "{validation.maintenance-interval.range}")
        @Max(value = 100_000, message = "{validation.maintenance-interval.range}")
        Integer maintenanceIntervalKm,

        /** Left out keeps 12 months. */
        @Min(value = 1, message = "{validation.maintenance-interval.range}")
        @Max(value = 60, message = "{validation.maintenance-interval.range}")
        Integer maintenanceIntervalMonths
) {
}
