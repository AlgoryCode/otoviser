package com.otoviser.backend.market.model;

import com.otoviser.backend.user.model.User;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** A business listed on OtoViser, owned by one {@code PROVIDER} account. */
@Entity
@Table(name = "businesses")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Business {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Same value as the owner's {@code users.business_uuid}. */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String district;

    @Column(nullable = false)
    private String address;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "business_categories", joinColumns = @JoinColumn(name = "business_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    @Builder.Default
    private Set<ServiceCategory> categories = EnumSet.noneOf(ServiceCategory.class);

    /** Prices the owner chose to show, per service; services without one show no price. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "business_prices", joinColumns = @JoinColumn(name = "business_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "category")
    @Builder.Default
    private Map<ServiceCategory, PriceRange> prices = new EnumMap<>(ServiceCategory.class);

    @Builder.Default
    @Column(nullable = false)
    private LocalTime openingTime = LocalTime.of(9, 0);

    @Builder.Default
    @Column(nullable = false)
    private LocalTime closingTime = LocalTime.of(18, 0);

    /** Weekly days off, stored as comma-separated {@link DayOfWeek} names. */
    @Builder.Default
    @Column(nullable = false)
    private String closedDays = "SUNDAY";

    /** How many vehicles the business takes into the same slot. */
    @Builder.Default
    @Column(nullable = false)
    private int slotCapacity = 1;

    /** Object key of the cover photo in the photo bucket; a new upload gets a new key. */
    private String photoKey;

    private String photoContentType;

    /** Tax certificate review; only {@link VerificationStatus#VERIFIED} shows the badge. */
    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(nullable = false)
    private VerificationStatus verificationStatus = VerificationStatus.NONE;

    /** The admin's reason when the document was rejected. */
    private String verificationNote;

    private Instant verifiedAt;

    /** Object key of the uploaded tax certificate (image or PDF); seen only by the owner's admin review. */
    private String documentKey;

    private String documentContentType;

    private Instant documentUploadedAt;

    /** Set when a platform admin took the listing down, with the reason shown to the owner. */
    private String suspendedReason;

    /** VKN (10 digits) or TCKN (11) given for the verified badge; {@code null} when only a document was sent. */
    private String taxNumber;

    private String taxOffice;

    /** Map position set by the owner; {@code null} until set. */
    private Double latitude;

    private Double longitude;

    /** Hidden from search when false; existing bookings stay. */
    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    public Set<DayOfWeek> closedDaySet() {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String name : closedDays.split(",")) {
            if (!name.isBlank()) {
                days.add(DayOfWeek.valueOf(name.trim()));
            }
        }
        return days;
    }

    public void setClosedDaySet(Set<DayOfWeek> days) {
        this.closedDays = String.join(",", days.stream().sorted().map(DayOfWeek::name).toList());
    }

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
