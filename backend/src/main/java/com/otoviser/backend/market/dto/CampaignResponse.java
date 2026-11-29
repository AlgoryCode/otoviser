package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.CampaignAction;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Campaign;
import com.otoviser.backend.market.model.ServiceCategory;

import java.time.LocalDate;

public record CampaignResponse(
        Long id,
        Long businessId,
        String businessName,
        String businessLocation,
        String businessPhotoVersion,
        String title,
        String description,
        ServiceCategory category,
        Integer discountPercent,
        LocalDate startsOn,
        LocalDate endsOn,
        CampaignAction action,
        /** For the "Hemen ara" button. */
        String businessPhone,
        /** Owner only: how many customers were notified; {@code null} elsewhere and before it went out. */
        Integer notifiedCount,
        /** Changes with each new image, for {@code GET /market/businesses/{b}/campaigns/{id}/photo?v=}; {@code null} = none. */
        String photoVersion
) {

    public static CampaignResponse from(Campaign campaign) {
        Business business = campaign.getBusiness();
        String key = business.getPhotoKey();
        String photoVersion = key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
        return new CampaignResponse(campaign.getId(), business.getId(), business.getName(),
                business.getDistrict() + ", " + business.getCity(), photoVersion, campaign.getTitle(),
                campaign.getDescription(), campaign.getCategory(), campaign.getDiscountPercent(), campaign.getStartsOn(),
                campaign.getEndsOn(), campaign.getAction(), business.getPhone(), null, version(campaign.getPhotoKey()));
    }

    private static String version(String key) {
        return key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
    }

    /** The business's own view, with the notification count. */
    public static CampaignResponse forOwner(Campaign campaign) {
        CampaignResponse r = from(campaign);
        return new CampaignResponse(r.id(), r.businessId(), r.businessName(), r.businessLocation(), r.businessPhotoVersion(),
                r.title(), r.description(), r.category(), r.discountPercent(), r.startsOn(), r.endsOn(), r.action(),
                r.businessPhone(), campaign.getNotifiedAt() == null ? null : campaign.getNotifiedCount(), r.photoVersion());
    }
}
