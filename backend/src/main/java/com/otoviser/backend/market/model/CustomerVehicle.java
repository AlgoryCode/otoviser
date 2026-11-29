package com.otoviser.backend.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.FetchType;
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
import java.time.LocalDate;

/** A customer's own car, picked in the booking form instead of typing the plate again. */
@Entity
@Table(name = "customer_vehicles")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class CustomerVehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private Long customerId;

    @Column(nullable = false)
    private String plate;

    /** Free text such as "Renault Clio 2019". */
    private String description;

    private Integer mileage;

    /** Next periodic inspection (muayene) date. */
    private LocalDate inspectionDue;

    /** The due date the 30-day reminder was sent for; a new due date gets a new reminder. */
    private LocalDate inspectionNotified;

    private LocalDate lastMaintenanceDate;

    private Integer lastMaintenanceKm;

    @Builder.Default
    @Column(nullable = false)
    private int maintenanceIntervalKm = 15_000;

    @Builder.Default
    @Column(nullable = false)
    private int maintenanceIntervalMonths = 12;

    /** The due point the maintenance reminder was sent for, so it goes out once per cycle. */
    private String maintenanceNotified;

    /** Next maintenance by date, {@code null} until the last one is known. */
    public LocalDate nextMaintenanceDate() {
        return lastMaintenanceDate == null ? null : lastMaintenanceDate.plusMonths(maintenanceIntervalMonths);
    }

    /** Next maintenance by mileage, {@code null} until the last one is known. */
    public Integer nextMaintenanceKm() {
        return lastMaintenanceKm == null ? null : lastMaintenanceKm + maintenanceIntervalKm;
    }

    /** Read-only view of {@link #customerId} for the QR code: the owner's name and phone. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", insertable = false, updatable = false)
    private com.otoviser.backend.user.model.User owner;

    // ---- Araç QR'ı (windshield code) ----

    /** Secret in the QR link; replaced when the owner rotates it. Set on first use for cars older than the QR. */
    @Column(unique = true)
    private String qrToken;

    /** Scanners may ask to be called back. */
    @Builder.Default
    @Column(nullable = false)
    private boolean acceptsCalls = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean showPlate = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean showVehicleInfo = true;

    /** Puts the owner's profile phone on the QR page so scanners can call directly. */
    @Column(nullable = false)
    private boolean showOwnerPhone;

    private String ownerNote;

    @Column(nullable = false)
    private long scanCount;

    private Instant lastScannedAt;

    /** Okundu bilgisi: off hides "seen" both ways, so the owner can read quietly. */
    @Builder.Default
    @Column(nullable = false)
    private boolean readReceipts = true;

    /** While paused the QR page tells scanners the owner cannot be reached and refuses new messages. */
    @Column(nullable = false)
    private boolean paused;

    /** End of the pause; {@code null} keeps it paused until the owner turns it back on. */
    private Instant pausedUntil;

    public boolean isPausedAt(Instant moment) {
        return paused && (pausedUntil == null || pausedUntil.isAfter(moment));
    }

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
