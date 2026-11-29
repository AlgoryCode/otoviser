package com.otoviser.backend.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** A photo the customer attached to a booking, a quote request or a review. */
@Entity
@Table(name = "market_photos")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class MarketPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private Long bookingId;

    @Column(updatable = false)
    private Long requestId;

    /** Set when the photo belongs to a customer's review of a business. */
    @Column(updatable = false)
    private Long reviewId;

    @Column(nullable = false, updatable = false)
    private String objectKey;

    @Column(nullable = false, updatable = false)
    private String contentType;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
