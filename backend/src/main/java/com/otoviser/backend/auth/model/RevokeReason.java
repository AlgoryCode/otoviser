package com.otoviser.backend.auth.model;

/** Why a refresh token stopped working; decides what a client hears when it comes back with it. */
public enum RevokeReason {
    /** Exchanged for its successor; still honoured for a short grace window (lost response, parallel refresh). */
    ROTATED,
    /** Signed out from this device. */
    LOGOUT,
    /** Closed from another device ("diğer cihazlardan çıkış yap") or by an admin. */
    REVOKED,
    PASSWORD_CHANGED,
    /** A rotated token came back after its grace window: treated as stolen. */
    REUSED,
    DEACTIVATED;

    public boolean signedOut() {
        return this != ROTATED;
    }
}
