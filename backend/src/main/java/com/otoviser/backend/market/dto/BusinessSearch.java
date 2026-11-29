package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.ServiceCategory;

import java.util.Set;

/**
 * Keşfet's search: what to match and how to order it.
 *
 * @param categories businesses offering at least one of them; empty = any
 * @param minPrice   with {@code maxPrice}: a priced service (of the chosen ones) whose range overlaps it
 * @param latitude   with {@code longitude}: the customer's position, for distances and {@link Sort#DISTANCE}
 * @param descending the other way round: Z→A, highest rating, most expensive, farthest first. Businesses with no
 *                   rating, price or position stay at the end either way.
 */
public record BusinessSearch(
        Set<ServiceCategory> categories,
        String city,
        String query,
        boolean favoritesOnly,
        boolean openNow,
        boolean verifiedOnly,
        Integer minPrice,
        Integer maxPrice,
        Sort sort,
        Double latitude,
        Double longitude,
        boolean descending
) {

    public enum Sort {
        /** By name, A→Z; the default. */
        NAME,
        /** Lowest average first (descending: best first), more reviews breaking ties; unrated last. */
        RATING,
        /** Cheapest relevant price first; businesses without prices last. */
        PRICE,
        /** Nearest first; businesses without a map position last. Needs the customer's position. */
        DISTANCE
    }

    public boolean hasPosition() {
        return latitude != null && longitude != null;
    }

    public static BusinessSearch favorites() {
        return new BusinessSearch(Set.of(), null, null, true, false, false, null, null, Sort.NAME, null, null, false);
    }
}
