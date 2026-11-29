package com.otoviser.backend.market.model;

/** An offer stays PENDING until the customer accepts it or another one. */
public enum OfferStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}
