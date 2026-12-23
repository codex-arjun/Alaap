package com.alaap.modules.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_privacy_settings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserPrivacySettings {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "profile_visibility", nullable = false, length = 20)
    @Builder.Default
    private VisibilityScope profileVisibility = VisibilityScope.EVERYONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "age_visibility", nullable = false, length = 20)
    @Builder.Default
    private FieldVisibility ageVisibility = FieldVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_visibility", nullable = false, length = 20)
    @Builder.Default
    private FieldVisibility genderVisibility = FieldVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "online_status_visibility", nullable = false, length = 20)
    @Builder.Default
    private VisibilityScope onlineStatusVisibility = VisibilityScope.CONNECTIONS;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_seen_visibility", nullable = false, length = 20)
    @Builder.Default
    private VisibilityScope lastSeenVisibility = VisibilityScope.CONNECTIONS;

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_request_policy", nullable = false, length = 20)
    @Builder.Default
    private ConnectionRequestPolicy connectionRequestPolicy = ConnectionRequestPolicy.EVERYONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "call_policy", nullable = false, length = 20)
    @Builder.Default
    private CallPolicy callPolicy = CallPolicy.CONNECTIONS;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public enum VisibilityScope { EVERYONE, CONNECTIONS, NOBODY }
    public enum FieldVisibility { EVERYONE, CONNECTIONS, PRIVATE }
    public enum ConnectionRequestPolicy { EVERYONE, CODE_ONLY, NOBODY }
    public enum CallPolicy { CONNECTIONS, NOBODY }
}
