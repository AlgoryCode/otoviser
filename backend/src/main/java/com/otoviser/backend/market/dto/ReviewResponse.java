package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.model.ServiceCategory;

import java.time.Instant;

/** Only the reviewer's first name and the initial of the surname are shown, e.g. "Zeynep K.". */
/**
 * @param reply    the business's answer, {@code null} until it replies
 * @param photoIds photos the customer added, served at {@code /market/businesses/{id}/reviews/{reviewId}/photos/{photoId}}
 */
public record ReviewResponse(Long id, int rating, String comment, String customerName, ServiceCategory category, Instant createdAt,
                             String reply, Instant repliedAt, java.util.List<Long> photoIds) {

    public static ReviewResponse from(Review review, java.util.List<Long> photoIds) {
        return new ReviewResponse(review.getId(), review.getRating(), review.getComment(),
                shortName(review.getCustomer().getFullName()), review.getBooking().getCategory(), review.getCreatedAt(),
                review.getReply(), review.getRepliedAt(), photoIds == null ? java.util.List.of() : photoIds);
    }

    static String shortName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}
