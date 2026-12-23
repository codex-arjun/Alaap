package com.alaap.modules.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_device_keys")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserDeviceKey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "key_id", nullable = false, length = 100)
    private String keyId;

    @Column(name = "device_name", length = 120)
    private String deviceName;

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String algorithm = "X25519";

    @Column(name = "public_key", nullable = false, columnDefinition = "text")
    private String publicKey;

    @Column(name = "signed_prekey", columnDefinition = "text")
    private String signedPrekey;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
