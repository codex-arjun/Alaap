package com.alaap.modules.connection.dto;

import com.alaap.modules.connection.entity.ConnectionRequest.Source;
import com.alaap.modules.connection.entity.ConnectionRequest.Status;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ConnectionDtos {

    private ConnectionDtos() {}

    public record SendRequestPayload(
            @NotNull UUID targetUserId,
            @NotNull Source source,
            @Size(max = 250) String note
    ) {}

    public record ConnectionRequestDto(
            UUID id,
            PublicProfileDto sender,
            PublicProfileDto receiver,
            Source source,
            Status status,
            String note,
            Instant createdAt,
            Instant respondedAt
    ) {}

    public record ConnectionDto(
            UUID connectionId,
            PublicProfileDto user,
            Instant connectedAt
    ) {}

    public record BlockUserRequest(
            @Size(max = 255) String reason
    ) {}

    public record BlockedUserDto(
            UUID userId,
            String username,
            String fullName,
            String avatarUrl,
            String reason,
            Instant blockedAt
    ) {}

    public record ReportUserRequest(
            @NotNull UUID reportedUserId,
            @NotBlank @Size(max = 80) String reason,
            @Size(max = 2000) String details
    ) {}
}
