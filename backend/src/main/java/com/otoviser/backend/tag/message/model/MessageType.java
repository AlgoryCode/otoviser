package com.otoviser.backend.tag.message.model;

public enum MessageType {
    MESSAGE,
    CALL_REQUEST,
    /** A scanner reports that the vehicle was hit or scratched, with a photo as evidence. */
    DAMAGE_REPORT,
    /** A scanner called the owner over the internet from the QR page; neither side sees a phone number. */
    VOICE_CALL
}
