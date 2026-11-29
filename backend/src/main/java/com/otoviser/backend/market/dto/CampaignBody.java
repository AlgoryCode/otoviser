package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.CampaignAction;
import com.otoviser.backend.market.model.ServiceCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CampaignBody(
        @NotBlank(message = "{validation.campaign-title.required}")
        @Size(max = 80, message = "{validation.campaign-title.size}")
        String title,

        @Size(max = 500, message = "{validation.note.size}")
        String description,

        ServiceCategory category,

        @Min(value = 1, message = "{validation.discount.range}")
        @Max(value = 90, message = "{validation.discount.range}")
        Integer discountPercent,

        @NotNull(message = "{validation.date.required}")
        LocalDate startsOn,

        @NotNull(message = "{validation.date.required}")
        LocalDate endsOn,

        /** The card's button; {@code null} = {@link CampaignAction#BOOK}. */
        CampaignAction action
) {
}
