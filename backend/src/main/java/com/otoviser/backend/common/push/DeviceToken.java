package com.otoviser.backend.common.push;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/** A phone's FCM token. One token belongs to the account last signed in on that phone. */
@Entity
@Table(name = "device_tokens")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class DeviceToken {

    @Id
    private String token;

    @Column(nullable = false)
    private Long userId;

    /** {@code ANDROID} or {@code IOS}. */
    @Column(nullable = false)
    private String platform;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
