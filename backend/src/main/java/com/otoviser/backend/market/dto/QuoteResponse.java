package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.QuoteRequest;
import com.otoviser.backend.market.model.QuoteStatus;
import com.otoviser.backend.market.model.ServiceCategory;

import java.time.Instant;
import java.util.List;

/**
 * A quote request. The customer sees every offer; a business sees only its own ([myOffer]) and the customer's
 * shortened name.
 */
public record QuoteResponse(
        Long id,
        ServiceCategory category,
        String city,
        String plate,
        String vehicle,
        String description,
        QuoteStatus status,
        Instant createdAt,
        List<Long> photoIds,
        int offerCount,
        Long acceptedOfferId,
        List<OfferResponse> offers,
        OfferResponse myOffer,
        String customerName
) {

    public static QuoteResponse forCustomer(QuoteRequest request, List<Long> photoIds, List<OfferResponse> offers) {
        return new QuoteResponse(request.getId(), request.getCategory(), request.getCity(), request.getPlate(),
                request.getVehicle(), request.getDescription(), request.getStatus(), request.getCreatedAt(), photoIds,
                offers.size(), request.getAcceptedOfferId(), offers, null, null);
    }

    public static QuoteResponse forProvider(QuoteRequest request, List<Long> photoIds, int offerCount, OfferResponse mine) {
        return new QuoteResponse(request.getId(), request.getCategory(), request.getCity(), request.getPlate(),
                request.getVehicle(), request.getDescription(), request.getStatus(), request.getCreatedAt(), photoIds,
                offerCount, null, List.of(), mine, ReviewResponse.shortName(request.getCustomer().getFullName()));
    }
}
