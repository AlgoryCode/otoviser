package com.otoviser.backend.auth.model;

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

/**
 * Long-lived credential that can be exchanged once for a new token pair. Only its SHA-256 hash is stored.
 * Every rotation keeps the {@code sessionId}, so one signed-in device is one session.
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(nullable = false, unique = true, updatable = false)
    private String tokenHash;

    @Column(nullable = false, updatable = false)
    private String sessionId;

    @Column(nullable = false, updatable = false)
    private Instant expiresAt;

    @Setter
    private Instant revokedAt;

    @Setter
    @Enumerated(EnumType.STRING)
    private RevokeReason revokeReason;

    /** Device the token was issued to, from the request that created it ({@code ClientInfo}). */
    private String ipAddress;

    private String userAgent;

    private String device;

    private String deviceType;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public void revoke(Instant now, RevokeReason reason) {
        this.revokedAt = now;
        this.revokeReason = reason;
    }

    public boolean isUsable(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }
}
