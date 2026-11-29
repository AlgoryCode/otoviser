package com.otoviser.backend.market.model;

/** OPEN takes offers; ACCEPTED once the customer picks one; CANCELLED when the customer withdraws it. */
public enum QuoteStatus {
    OPEN,
    ACCEPTED,
    CANCELLED
}
