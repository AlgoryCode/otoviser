package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.ServiceCategory;
import com.otoviser.backend.market.model.VerificationStatus;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * @param photoVersion  {@code null} when the business has no photo
 * @param ratingAverage {@code null} until the first review
 * @param openNow       open at this moment in the app's time zone
 * @param favorite      saved by the calling customer
 * @param verified      tax certificate approved by OtoViser: the "Onaylı işletme" badge
 * @param verification  review state of the tax certificate; only in the owner's own view
 * @param verificationNote reason of a rejection; only in the owner's own view
 * @param suspendedReason why OtoViser took the listing down; only in the owner's own view
 * @param latitude      map position; {@code null} until the owner sets it
 * @param distanceKm    from the customer's position when the search sent one and the business has a position
 */
public record BusinessResponse(
        Long id,
        UUID uuid,
        String name,
        String description,
        String phone,
        String city,
        String district,
        String address,
        List<ServiceCategory> categories,
        int slotCapacity,
        boolean active,
        String photoVersion,
        List<PriceDto> prices,
        LocalTime openingTime,
        LocalTime closingTime,
        List<DayOfWeek> closedDays,
        Double ratingAverage,
        long ratingCount,
        boolean openNow,
        boolean favorite,
        boolean verified,
        VerificationStatus verification,
        String verificationNote,
        String suspendedReason,
        Double latitude,
        Double longitude,
        Double distanceKm,
        /** Owner and admin only. */
        String taxNumber,
        String taxOffice,
        /** Owner and admin only: a tax certificate was uploaded. */
        Boolean hasDocument,
        /** Customers: the first bookable slot in the next {@code NEXT_FREE_DAYS} days; {@code null} when none. */
        java.time.LocalDateTime nextFreeSlot
) {

    /** The same business with its first free slot filled in. */
    public BusinessResponse withNextFreeSlot(java.time.LocalDateTime slot) {
        return new BusinessResponse(id, uuid, name, description, phone, city, district, address, categories, slotCapacity, active,
                photoVersion, prices, openingTime, closingTime, closedDays, ratingAverage, ratingCount, openNow, favorite, verified,
                verification, verificationNote, suspendedReason, latitude, longitude, distanceKm, taxNumber, taxOffice, hasDocument, slot);
    }

    /** Review totals of one business. */
    public record Rating(Double average, long count) {
        public static final Rating NONE = new Rating(null, 0);
    }

    public static BusinessResponse from(Business business, Rating rating, boolean openNow, boolean favorite, boolean ownerView) {
        return from(business, rating, openNow, favorite, ownerView, null);
    }

    public static BusinessResponse from(Business business, Rating rating, boolean openNow, boolean favorite, boolean ownerView,
                                        Double distanceKm) {
        List<PriceDto> prices = business.getPrices().entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .map(e -> new PriceDto(e.getKey(), e.getValue().min(), e.getValue().max()))
                .toList();
        Double average = rating.average() == null ? null : Math.round(rating.average() * 10) / 10.0;
        return new BusinessResponse(business.getId(), business.getUuid(), business.getName(), business.getDescription(),
                business.getPhone(), business.getCity(), business.getDistrict(), business.getAddress(),
                business.getCategories().stream().sorted().toList(), business.getSlotCapacity(), business.isActive(),
                photoVersion(business), prices, business.getOpeningTime(), business.getClosingTime(),
                business.closedDaySet().stream().sorted().toList(), average, rating.count(), openNow, favorite,
                business.getVerificationStatus() == VerificationStatus.VERIFIED,
                ownerView ? business.getVerificationStatus() : null,
                ownerView ? business.getVerificationNote() : null,
                ownerView ? business.getSuspendedReason() : null,
                business.getLatitude(), business.getLongitude(), distanceKm,
                ownerView ? business.getTaxNumber() : null, ownerView ? business.getTaxOffice() : null,
                ownerView ? business.getDocumentKey() != null : null, null);
    }

    /** Part of the photo URL ({@code ?v=}) that changes with every upload, so clients can cache by URL. */
    private static String photoVersion(Business business) {
        String key = business.getPhotoKey();
        return key == null ? null : key.substring(key.lastIndexOf('/') + 1, key.lastIndexOf('.'));
    }
}
