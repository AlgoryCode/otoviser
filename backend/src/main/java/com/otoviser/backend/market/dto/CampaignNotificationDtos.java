package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.NotNull;

/** Campaign detail for a customer, and the switches for campaign notifications. */
public final class CampaignNotificationDtos {

    private CampaignNotificationDtos() {
    }

    /**
     * @param running       still within its dates
     * @param notifications whether this business's campaign notifications are on for the customer
     * @param consent       the customer's general choice; {@code null} = not asked yet
     */
    public record CampaignDetail(CampaignResponse campaign, boolean running, boolean notifications, Boolean consent) {
    }

    public record Toggle(@NotNull(message = "{validation.enabled.required}") Boolean enabled) {
    }

    /** {@code enabled} is {@code null} until the customer answers. */
    public record Consent(Boolean enabled) {
    }
}
