package com.alaap.modules.admin.dto;

import com.alaap.modules.admin.entity.AdminUser;
import com.alaap.modules.connection.entity.UserReport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AdminDtos {

    private AdminDtos() {}

    public record AdminLoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record AdminLoginResponse(
            String accessToken,
            String tokenType,
            long expiresInSeconds,
            AdminProfileDto admin
    ) {}

    public record AdminProfileDto(
            UUID id,
            String username,
            String fullName,
            AdminUser.Role role,
            Instant lastLoginAt
    ) {}

    public record DashboardOverviewDto(
            long totalUsers,
            long onlineUsers,
            long totalConnections,
            long totalMessagesCount,
            long activeCalls,
            long totalGroups,
            long newRegistrationsToday,
            long newRegistrationsWeek,
            long newRegistrationsMonth,
            long suspendedAccounts,
            long openReports,
            long voiceCallsCount,
            long videoCallsCount
    ) {}

    public record AdminUserRowDto(
            UUID id,
            String username,
            String fullName,
            String status,
            long connectionCount,
            boolean online,
            Instant lastActiveAt,
            Instant createdAt
    ) {}

    public record UpdateUserStatusRequest(
            @NotBlank String status, // ACTIVE | SUSPENDED
            @Size(max = 500) String reason
    ) {}

    public record ConnectionEdgeDto(
            UUID id,
            UUID userAId,
            String userAUsername,
            UUID userBId,
            String userBUsername,
            String status,
            Instant createdAt
    ) {}

    public record ReportRowDto(
            UUID id,
            UUID reporterId,
            String reporterUsername,
            UUID reportedUserId,
            String reportedUsername,
            String reason,
            String details,
            UserReport.Status status,
            String resolutionNote,
            Instant createdAt,
            Instant resolvedAt
    ) {}

    public record ResolveReportRequest(
            @NotNull UserReport.Status status,
            @Size(max = 1000) String resolutionNote
    ) {}

    public record DailyPointDto(
            String date,
            long registrations,
            long activeUsers,
            long messagesCount
    ) {}

    public record AnalyticsDto(
            long dau,
            long mau,
            long voiceCalls,
            long videoCalls,
            long acceptedConnections,
            long pendingRequests,
            long blockedRelationships,
            List<DailyPointDto> series
    ) {}

    public record AuditLogDto(
            UUID id,
            UUID adminId,
            String adminUsername,
            String action,
            String targetType,
            UUID targetId,
            Map<String, Object> metadata,
            Instant createdAt
    ) {}
}
