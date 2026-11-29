package com.otoviser.backend.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;

/** How far one participant has read a booking's messages. */
@Entity
@Table(name = "conversation_reads")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ConversationRead {

    @EmbeddedId
    private Key id;

    @Column(nullable = false)
    private Instant lastReadAt;

    @Embeddable
    public record Key(@Column(name = "booking_id") Long bookingId, @Column(name = "user_id") Long userId) implements Serializable {
    }
}
