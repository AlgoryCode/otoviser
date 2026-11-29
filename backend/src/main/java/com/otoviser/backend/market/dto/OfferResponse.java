package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.OfferStatus;
import com.otoviser.backend.market.model.QuoteOffer;

import java.time.Instant;

public record OfferResponse(
        Long id,
        Long businessId,
        String businessName,
        String businessLocation,
        String businessPhotoVersion,
        int min,
        Integer max,
        String note,
        OfferStatus status,
        Instant createdAt
) {

    public static OfferResponse from(QuoteOffer offer) {
        Business business = offer.getBusiness();
        String key = business.getPhotoKey();
        String photoVersion = key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
        return new OfferResponse(offer.getId(), business.getId(), business.getName(),
                business.getDistrict() + ", " + business.getCity(), photoVersion, offer.getPriceMin(), offer.getPriceMax(),
                offer.getNote(), offer.getStatus(), offer.getCreatedAt());
    }
}
