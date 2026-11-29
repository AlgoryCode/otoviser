package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.ServiceCategory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One row of the Messages tab, seen from the caller's side: a booking with messages, or a "Soru sor" thread
 * ({@code inquiryId} set; the booking fields are then {@code null}).
 *
 * @param counterpart the business's name for a customer, the customer's name for a business
 * @param lastMine    the newest message was sent by the caller
 * @param match       with a search: the newest message containing the words, shortened around them; {@code null} when
 *                    the conversation matched by name, plate or service
 */
public record ConversationResponse(
        Long bookingId,
        String counterpart,
        Long businessId,
        String businessPhotoVersion,
        ServiceCategory category,
        LocalDate date,
        LocalTime startTime,
        BookingStatus status,
        String plate,
        String lastMessage,
        boolean lastMine,
        Instant lastAt,
        long unread,
        String match,
        Long inquiryId
) {
}
