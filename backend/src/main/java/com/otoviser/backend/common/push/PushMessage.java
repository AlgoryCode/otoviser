package com.otoviser.backend.common.push;

/**
 * What a push shows; [bookingId], [campaignId] or [tagMessageId] (a QR scanner's message) lets the app open that
 * screen when the notification is tapped.
 */
public record PushMessage(String title, String body, Long bookingId, Long campaignId, Long tagMessageId) {

    public PushMessage(String title, String body, Long bookingId) {
        this(title, body, bookingId, null, null);
    }

    public PushMessage(String title, String body, Long bookingId, Long campaignId) {
        this(title, body, bookingId, campaignId, null);
    }

    public static PushMessage forTag(String title, String body, Long tagMessageId) {
        return new PushMessage(title, body, null, null, tagMessageId);
    }
}
