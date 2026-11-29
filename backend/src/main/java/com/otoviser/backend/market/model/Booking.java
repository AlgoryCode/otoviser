package com.otoviser.backend.market.model;

import com.otoviser.backend.user.model.User;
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
import java.time.LocalTime;

/** A customer's request for a service at a business, at one slot. */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id", nullable = false, updatable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private User customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceCategory category;

    @Column(name = "booking_date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private String plate;

    /** Free text such as "Renault Clio 2019". */
    private String vehicle;

    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    /** The technician doing the job, chosen by the customer or assigned by the business; {@code null} = not assigned. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id")
    private BusinessStaff staff;

    /** The campaign the customer booked with; {@code null} when none or the campaign was deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id")
    private Campaign campaign;

    /** Copied from the campaign when booked, so the booking keeps them after the campaign changes or is deleted. */
    private String campaignTitle;

    private Integer campaignDiscount;

    /** Reason given when the business rejects or either side cancels. */
    private String statusNote;

    /** Set once the day-before reminder went out. */
    @Builder.Default
    @Column(nullable = false)
    private boolean reminderSent = false;

    /** Set once the "Bugün randevunuz var" reminder went out (or the booking had already started). */
    @Builder.Default
    @Column(nullable = false)
    private boolean sameDayReminderSent = false;

    /** When the business marked it done; the review reminder counts from here. */
    private java.time.Instant completedAt;

    /** Set once the "Nasıldı?" reminder went out (or was not needed). */
    @Builder.Default
    @Column(nullable = false)
    private boolean reviewReminderSent = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
