package com.alaap.modules.user.dto;

import com.alaap.modules.user.entity.UserPrivacySettings.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;

public final class UserDtos {

    private UserDtos() {}

    public record MyProfileDto(
            UUID id,
            String username,
            String fullName,
            int age,
            String gender,
            String bio,
            String country,
            String preferredLanguage,
            String avatarUrl,
            String connectionCode,
            String qrToken,
            String status,
            Instant lastActiveAt,
            Instant createdAt,
            PrivacySettingsDto privacy
    ) {}

    public record PublicProfileDto(
            UUID id,
            String username,
            String fullName,
            Integer age,
            String gender,
            String bio,
            String country,
            String avatarUrl,
            Boolean online,
            Instant lastActiveAt,
            String connectionStatus
    ) {}

    public record UpdateProfileRequest(
            @Size(min = 2, max = 100) String fullName,
            @Min(13) @Max(120) Integer age,
            @Size(max = 30) String gender,
            @Size(max = 500) String bio,
            @Size(max = 80) String country,
            @Size(max = 20) String preferredLanguage,
            @Size(max = 512) String avatarUrl
    ) {}

    public record PrivacySettingsDto(
            VisibilityScope profileVisibility,
            FieldVisibility ageVisibility,
            FieldVisibility genderVisibility,
            VisibilityScope onlineStatusVisibility,
            VisibilityScope lastSeenVisibility,
            ConnectionRequestPolicy connectionRequestPolicy,
            CallPolicy callPolicy
    ) {}

    public record ConnectionCodeDto(
            String code,
            String qrToken,
            String qrPayload,
            Instant createdAt,
            Instant rotatedAt
    ) {}

    public record RegisterDeviceKeyRequest(
            @NotBlank @Size(max = 100) String keyId,
            @Size(max = 120) String deviceName,
            @Size(max = 40) String algorithm,
            @NotBlank String publicKey,
            String signedPrekey
    ) {}

    public record DeviceKeyDto(
            UUID id,
            UUID userId,
            String keyId,
            String deviceName,
            String algorithm,
            String publicKey,
            String signedPrekey,
            Instant createdAt
    ) {}

    public record RegisterFcmTokenRequest(
            @NotBlank @Size(max = 512) String token,
            @NotBlank @Pattern(regexp = "ANDROID|IOS|WEB") String platform
    ) {}
}
