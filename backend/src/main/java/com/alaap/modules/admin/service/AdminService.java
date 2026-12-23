package com.alaap.modules.admin.service;

import com.alaap.common.ApiException;
import com.alaap.modules.admin.dto.AdminDtos.*;
import com.alaap.modules.admin.entity.AdminAuditLog;
import com.alaap.modules.admin.entity.AdminUser;
import com.alaap.modules.admin.repository.AdminAuditLogRepository;
import com.alaap.modules.admin.repository.AdminUserRepository;
import com.alaap.modules.calling.entity.CallRecord;
import com.alaap.modules.calling.repository.CallRecordRepository;
import com.alaap.modules.connection.entity.ConnectionRequest;
import com.alaap.modules.connection.entity.UserConnection;
import com.alaap.modules.connection.entity.UserReport;
import com.alaap.modules.connection.repository.BlockedUserRepository;
import com.alaap.modules.connection.repository.ConnectionRequestRepository;
import com.alaap.modules.connection.repository.UserConnectionRepository;
import com.alaap.modules.connection.repository.UserReportRepository;
import com.alaap.modules.messaging.repository.ChatGroupRepository;
import com.alaap.modules.messaging.repository.ChatMessageRepository;
import com.alaap.modules.presence.PresenceService;
import com.alaap.modules.user.entity.User;
import com.alaap.modules.user.repository.UserProfileRepository;
import com.alaap.modules.user.repository.UserRepository;
import com.alaap.modules.user.repository.UserSessionRepository;
import com.alaap.security.CryptoUtils;
import com.alaap.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminUserRepository adminUserRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final UserSessionRepository sessionRepository;
    private final UserConnectionRepository connectionRepository;
    private final ConnectionRequestRepository requestRepository;
    private final BlockedUserRepository blockedRepository;
    private final UserReportRepository reportRepository;
    private final ChatMessageRepository messageRepository;
    private final ChatGroupRepository groupRepository;
    private final CallRecordRepository callRepository;
    private final PresenceService presenceService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AdminLoginResponse login(AdminLoginRequest req, String clientIp) {
        AdminUser admin = adminUserRepository.findByUsernameIgnoreCase(req.username().trim())
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid administrator credentials"));
        if (!admin.isActive()) {
            throw ApiException.forbidden("ADMIN_DISABLED", "Administrator account is disabled");
        }
        if (!passwordEncoder.matches(req.password(), admin.getPasswordHash())) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid administrator credentials");
        }
        admin.setLastLoginAt(Instant.now());
        adminUserRepository.save(admin);

        logAction(admin, "ADMIN_LOGIN", "ADMIN", admin.getId(), Map.of("username", admin.getUsername()), clientIp);

        String token = jwtService.generateAdminAccessToken(admin.getId(), admin.getUsername(), admin.getRole().name());
        return new AdminLoginResponse(
                token,
                "Bearer",
                jwtService.getAccessTtlSeconds() * 2,
                new AdminProfileDto(admin.getId(), admin.getUsername(), admin.getFullName(), admin.getRole(), admin.getLastLoginAt())
        );
    }

    @Transactional(readOnly = true)
    public DashboardOverviewDto getOverview() {
        Instant now = Instant.now();
        return new DashboardOverviewDto(
                userRepository.countByStatusNot(User.UserStatus.DELETED),
                presenceService.countOnlineUsers(),
                connectionRepository.countByStatus(UserConnection.Status.ACTIVE),
                messageRepository.count(), // Count only — contents are E2EE and never exposed
                callRepository.countByStatusIn(List.of(CallRecord.Status.RINGING, CallRecord.Status.ACTIVE)),
                groupRepository.count(),
                userRepository.countByCreatedAtAfter(now.minus(1, ChronoUnit.DAYS)),
                userRepository.countByCreatedAtAfter(now.minus(7, ChronoUnit.DAYS)),
                userRepository.countByCreatedAtAfter(now.minus(30, ChronoUnit.DAYS)),
                userRepository.countByStatus(User.UserStatus.SUSPENDED),
                reportRepository.countByStatus(UserReport.Status.OPEN),
                callRepository.countByCallType(CallRecord.CallType.VOICE),
                callRepository.countByCallType(CallRecord.CallType.VIDEO)
        );
    }

    @Transactional(readOnly = true)
    public Page<AdminUserRowDto> listUsers(String query, Pageable pageable) {
        return userRepository.searchAdmin(query != null ? query.trim() : "", pageable).map(u -> {
            String fullName = profileRepository.findByUserId(u.getId())
                    .map(p -> p.getFullName()).orElse(u.getUsername());
            return new AdminUserRowDto(
                    u.getId(),
                    u.getUsername(),
                    fullName,
                    u.getStatus().name(),
                    connectionRepository.countActiveForUser(u.getId()),
                    presenceService.isOnline(u.getId()),
                    u.getLastActiveAt(),
                    u.getCreatedAt()
            );
        });
    }

    @Transactional
    public AdminUserRowDto updateUserStatus(UUID adminId, UUID targetUserId, UpdateUserStatusRequest req, String clientIp) {
        AdminUser admin = getAdmin(adminId);
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));

        User.UserStatus next = User.UserStatus.valueOf(req.status().trim().toUpperCase());
        if (next == User.UserStatus.DELETED) {
            throw ApiException.badRequest("INVALID_STATUS", "Admins may only suspend or reactivate accounts");
        }
        String previous = user.getStatus().name();
        user.setStatus(next);
        userRepository.save(user);

        if (next == User.UserStatus.SUSPENDED) {
            sessionRepository.revokeAllForUser(targetUserId);
            presenceService.markOffline(targetUserId);
        }

        Map<String, Object> meta = new HashMap<>();
        meta.put("previousStatus", previous);
        meta.put("newStatus", next.name());
        if (req.reason() != null) meta.put("reason", req.reason());
        logAction(admin, "UPDATE_USER_STATUS", "USER", targetUserId, meta, clientIp);

        String fullName = profileRepository.findByUserId(user.getId())
                .map(p -> p.getFullName()).orElse(user.getUsername());
        return new AdminUserRowDto(
                user.getId(), user.getUsername(), fullName, user.getStatus().name(),
                connectionRepository.countActiveForUser(user.getId()),
                presenceService.isOnline(user.getId()), user.getLastActiveAt(), user.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public Page<ConnectionEdgeDto> listConnections(Pageable pageable) {
        return connectionRepository.findByStatusOrderByCreatedAtDesc(UserConnection.Status.ACTIVE, pageable)
                .map(c -> new ConnectionEdgeDto(
                        c.getId(),
                        c.getUserA().getId(), c.getUserA().getUsername(),
                        c.getUserB().getId(), c.getUserB().getUsername(),
                        c.getStatus().name(), c.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public Page<ConnectionEdgeDto> listPendingRequests(Pageable pageable) {
        return requestRepository.findByStatusOrderByCreatedAtDesc(ConnectionRequest.Status.PENDING, pageable)
                .map(r -> new ConnectionEdgeDto(
                        r.getId(),
                        r.getSender().getId(), r.getSender().getUsername(),
                        r.getReceiver().getId(), r.getReceiver().getUsername(),
                        r.getStatus().name(), r.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public Page<ConnectionEdgeDto> listBlocks(Pageable pageable) {
        return blockedRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(b -> new ConnectionEdgeDto(
                        b.getId(),
                        b.getBlocker().getId(), b.getBlocker().getUsername(),
                        b.getBlocked().getId(), b.getBlocked().getUsername(),
                        "BLOCKED", b.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public Page<ReportRowDto> listReports(String statusFilter, Pageable pageable) {
        Page<UserReport> page = (statusFilter != null && !statusFilter.isBlank())
                ? reportRepository.findByStatusOrderByCreatedAtDesc(UserReport.Status.valueOf(statusFilter.toUpperCase()), pageable)
                : reportRepository.findAllByOrderByCreatedAtDesc(pageable);
        return page.map(this::toReportDto);
    }

    @Transactional
    public ReportRowDto resolveReport(UUID adminId, UUID reportId, ResolveReportRequest req, String clientIp) {
        AdminUser admin = getAdmin(adminId);
        UserReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> ApiException.notFound("REPORT_NOT_FOUND", "Report not found"));
        report.setStatus(req.status());
        report.setHandledByAdminId(admin.getId());
        report.setResolutionNote(req.resolutionNote());
        if (req.status() == UserReport.Status.RESOLVED || req.status() == UserReport.Status.DISMISSED) {
            report.setResolvedAt(Instant.now());
        }
        reportRepository.save(report);

        logAction(admin, "RESOLVE_REPORT", "REPORT", reportId,
                Map.of("status", req.status().name()), clientIp);

        return toReportDto(report);
    }

    @Transactional(readOnly = true)
    public AnalyticsDto getAnalytics(int days) {
        int bounded = Math.max(7, Math.min(days, 90));
        Instant now = Instant.now();
        long dau = userRepository.countByLastActiveAtAfter(now.minus(1, ChronoUnit.DAYS));
        long mau = userRepository.countByLastActiveAtAfter(now.minus(30, ChronoUnit.DAYS));

        List<DailyPointDto> series = new ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<User> allUsers = userRepository.findAll();

        for (int i = bounded - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            Instant start = day.atStartOfDay(ZoneOffset.UTC).toInstant();
            Instant end = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

            long regs = allUsers.stream()
                    .filter(u -> !u.getCreatedAt().isBefore(start) && u.getCreatedAt().isBefore(end))
                    .count();
            long active = allUsers.stream()
                    .filter(u -> u.getLastActiveAt() != null
                            && !u.getLastActiveAt().isBefore(start) && u.getLastActiveAt().isBefore(end))
                    .count();
            long msgs = messageRepository.countByCreatedAtBetween(start, end);
            series.add(new DailyPointDto(day.toString(), regs, active, msgs));
        }

        return new AnalyticsDto(
                dau,
                mau,
                callRepository.countByCallType(CallRecord.CallType.VOICE),
                callRepository.countByCallType(CallRecord.CallType.VIDEO),
                connectionRepository.countByStatus(UserConnection.Status.ACTIVE),
                requestRepository.countByStatus(ConnectionRequest.Status.PENDING),
                blockedRepository.count(),
                series
        );
    }

    @Transactional(readOnly = true)
    public Page<AuditLogDto> listAuditLogs(Pageable pageable) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable).map(l -> new AuditLogDto(
                l.getId(),
                l.getAdmin().getId(),
                l.getAdmin().getUsername(),
                l.getAction(),
                l.getTargetType(),
                l.getTargetId(),
                l.getMetadata(),
                l.getCreatedAt()
        ));
    }

    private void logAction(AdminUser admin, String action, String targetType, UUID targetId,
                           Map<String, Object> metadata, String clientIp) {
        auditLogRepository.save(AdminAuditLog.builder()
                .admin(admin)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .metadata(metadata != null ? metadata : Map.of())
                .ipHash(clientIp != null ? CryptoUtils.sha256Hex(clientIp) : null)
                .build());
    }

    private AdminUser getAdmin(UUID adminId) {
        return adminUserRepository.findById(adminId)
                .orElseThrow(() -> ApiException.unauthorized("ADMIN_NOT_FOUND", "Administrator not found"));
    }

    private ReportRowDto toReportDto(UserReport r) {
        return new ReportRowDto(
                r.getId(),
                r.getReporter().getId(), r.getReporter().getUsername(),
                r.getReportedUser().getId(), r.getReportedUser().getUsername(),
                r.getReason(), r.getDetails(), r.getStatus(),
                r.getResolutionNote(), r.getCreatedAt(), r.getResolvedAt()
        );
    }
}
