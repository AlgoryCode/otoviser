package com.otoviser.backend.tag.message.model;

import com.otoviser.backend.market.model.CustomerVehicle;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tag_messages")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false, updatable = false)
    private CustomerVehicle vehicle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MessageType type;

    private String senderName;

    private String senderPhone;

    private String content;

    @Setter
    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Setter
    @Column(nullable = false)
    private boolean archived;

    /** Secret handed to the visitor so the QR page can show the owner's replies. */
    @Column(unique = true, updatable = false)
    private String conversationToken;

    /** Damage report photo inside the vehicle photo storage. */
    @Column(updatable = false)
    private String photoPath;

    /** Only for {@link MessageType#VOICE_CALL}. */
    @Setter
    @Enumerated(EnumType.STRING)
    private CallStatus callStatus;

    @Setter
    private Integer callDurationSeconds;

    /** Last time the visitor's QR page showed the conversation; drives the owner's "seen" mark. */
    @Setter
    private Instant visitorSeenAt;

    /** Latest entry of the conversation, so the inbox lists active chats first. */
    @Builder.Default
    @Column(nullable = false)
    private Instant lastActivityAt = Instant.now();

    @Builder.Default
    @OneToMany(mappedBy = "message", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt")
    @BatchSize(size = 50)
    private List<MessageReply> replies = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public MessageReply addReply(ReplyAuthor author, String content) {
        MessageReply reply = MessageReply.builder().message(this).author(author).content(content).build();
        replies.add(reply);
        lastActivityAt = Instant.now();
        return reply;
    }
}
