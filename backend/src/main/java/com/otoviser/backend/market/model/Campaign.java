package com.otoviser.backend.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

/** A business's announcement, e.g. "Bu hafta bakımda %15 indirim", shown between [startsOn] and [endsOn]. */
@Entity
@Table(name = "campaigns")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Campaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id", nullable = false, updatable = false)
    private Business business;

    @Column(nullable = false)
    private String title;

    private String description;

    /** The service it applies to; {@code null} for the whole business. */
    @Enumerated(EnumType.STRING)
    private ServiceCategory category;

    private Integer discountPercent;

    /** The card's button. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CampaignAction action = CampaignAction.BOOK;

    @Column(nullable = false)
    private LocalDate startsOn;

    @Column(nullable = false)
    private LocalDate endsOn;

    /** Optional image, stored like the business cover photo. */
    private String photoKey;

    private String photoContentType;

    /** When the campaign notification went out; {@code null} = not yet. */
    private Instant notifiedAt;

    /** How many customers it was sent to. */
    @Builder.Default
    @Column(nullable = false)
    private int notifiedCount = 0;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
