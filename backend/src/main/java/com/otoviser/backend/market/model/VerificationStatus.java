package com.otoviser.backend.market.model;

/** Where a business's tax certificate review stands. */
public enum VerificationStatus {
    /** No document uploaded yet. */
    NONE,
    /** Uploaded, waiting for a platform admin. */
    PENDING,
    VERIFIED,
    REJECTED
}
