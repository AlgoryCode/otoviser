package com.otoviser.backend.market.model;

/** The button on a campaign card, chosen by the business. */
public enum CampaignAction {
    /** "Randevu al": opens the booking form with the campaign chosen. */
    BOOK,
    /** "Hemen ara": calls the business. */
    CALL,
    /** An announcement without a button. */
    NONE
}
