package com.otoviser.backend.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import java.util.UUID;

/** An account: workshop staff ({@link Role#ADMIN}, {@link Role#STAFF}) or an OtoViser customer or provider. */
@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class User {

    public static final int DEFAULT_ANNUAL_LEAVE_DAYS = 14;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Business (servis işletmesi) the user works for or owns: created at first setup and inherited by staff
     * accounts; for an OtoViser provider it is the listed business's UUID. Customers have none.
     */
    @Column(updatable = false)
    private UUID businessUuid;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    private String phone;

    /** Job title shown in lists, e.g. "Usta" or "Kaportacı". */
    private String position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Builder.Default
    @Column(nullable = false)
    private int annualLeaveDays = DEFAULT_ANNUAL_LEAVE_DAYS;

    /** Former staff stay for history (work orders, leaves) but can no longer sign in. */
    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    /** Set when the owner deleted the account; name, e-mail and phone are anonymised at that moment. */
    private Instant deletedAt;

    /**
     * OtoViser businesses confirm their e-mail with a 6-digit code before using the app (accounts that existed
     * before verification was introduced count as verified). Customers and workshop accounts are never asked.
     */
    @Builder.Default
    @Column(nullable = false)
    private boolean emailVerified = true;

    /** BCrypt hash of the last e-mail verification code; cleared once used. */
    private String emailVerificationCodeHash;

    private Instant emailVerificationExpiresAt;

    private Instant emailVerificationSentAt;

    @Builder.Default
    @Column(nullable = false)
    private int emailVerificationAttempts = 0;

    /** Too many wrong codes: no checks (and no new code) until then. */
    private Instant emailVerificationLockedUntil;

    /** OtoViser customers: may businesses they know send campaign notifications? {@code null} = not asked yet. */
    private Boolean campaignConsent;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
