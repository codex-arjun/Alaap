package com.alaap.modules.auth.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 100) String fullName,
            @NotNull @Min(13) @Max(120) Integer age,
            @NotBlank @Size(max = 30) String gender,
            @NotBlank @Size(min = 3, max = 32)
            @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Username may only contain letters, numbers, dots, underscores, and hyphens")
            String username,
            @NotBlank @Size(min = 8, max = 128) String password,
            @Size(max = 500) String bio,
            @Size(max = 80) String country,
            @Size(max = 20) String preferredLanguage,
            @Size(max = 120) String deviceName,
            @Size(max = 30) String devicePlatform
    ) {}

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password,
            @Size(max = 120) String deviceName,
            @Size(max = 30) String devicePlatform
    ) {}

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record RecoverPasswordRequest(
            @NotBlank String username,
            @NotBlank String recoveryCode,
            @NotBlank @Size(min = 8, max = 128) String newPassword
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword
    ) {}

    public record AuthUserSummary(
            UUID id,
            String username,
            String fullName,
            String connectionCode,
            String qrToken,
            String avatarUrl,
            String status
    ) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresInSeconds,
            AuthUserSummary user,
            List<String> recoveryCodes
    ) {}

    public record SessionDto(
            UUID id,
            String deviceName,
            String devicePlatform,
            boolean revoked,
            Instant lastUsedAt,
            Instant expiresAt,
            Instant createdAt
    ) {}
}
