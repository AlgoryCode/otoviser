package com.otoviser.backend.tag.message.model;

public enum CallStatus {
    RINGING,
    ANSWERED,
    /** Nobody answered in time, or the visitor hung up while it was ringing. */
    MISSED,
    DECLINED
}
