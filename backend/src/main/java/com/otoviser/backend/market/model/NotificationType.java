package com.otoviser.backend.market.model;

public enum NotificationType {
    BOOKING_REQUESTED,
    BOOKING_CONFIRMED,
    BOOKING_REJECTED,
    BOOKING_CANCELLED,
    BOOKING_COMPLETED,
    BOOKING_REMINDER,
    NEW_MESSAGE,
    NEW_REVIEW,
    INSPECTION_DUE,
    MAINTENANCE_DUE,
    NEW_QUOTE_REQUEST,
    NEW_OFFER,
    OFFER_ACCEPTED,
    VERIFICATION_APPROVED,
    VERIFICATION_REJECTED,
    /** A message from the OtoViser team: listing suspended or restored, a report reviewed. */
    ADMIN_NOTICE,
    REVIEW_REPLY,
    /** A business the customer knows started a campaign. */
    CAMPAIGN,
    /** A few hours after a completed job: "Nasıldı?" */
    REVIEW_REMINDER
}
