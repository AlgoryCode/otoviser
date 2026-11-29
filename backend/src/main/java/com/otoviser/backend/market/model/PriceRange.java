package com.otoviser.backend.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Price of a service in whole liras; [max] is null for a fixed price. */
@Embeddable
public record PriceRange(@Column(name = "price_min", nullable = false) int min, @Column(name = "price_max") Integer max) {
}
