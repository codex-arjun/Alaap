package com.alaap.modules.messaging.entity;

import com.alaap.modules.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "messages")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "client_message_id")
    private UUID clientMessageId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageType type;

    @Column(nullable = false, columnDefinition = "text")
    private String ciphertext;

    @Column(nullable = false, length = 128)
    private String nonce;

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String algorithm = "AES-256-GCM";

    @Column(name = "sender_key_id", length = 100)
    private String senderKeyId;

    @Column(name = "reply_to_message_id")
    private UUID replyToMessageId;

    @Column(nullable = false)
    @Builder.Default
    private boolean forwarded = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean edited = false;

    @Column(name = "deleted_for_everyone", nullable = false)
    @Builder.Default
    private boolean deletedForEveryone = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "edited_at")
    private Instant editedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public enum MessageType { TEXT, IMAGE, VIDEO, DOCUMENT, VOICE, SYSTEM }
}
