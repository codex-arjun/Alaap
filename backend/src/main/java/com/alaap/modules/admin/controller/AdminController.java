package com.alaap.modules.admin.controller;

import com.alaap.common.ApiResponse;
import com.alaap.common.PageResponse;
import com.alaap.modules.admin.dto.AdminDtos.*;
import com.alaap.modules.admin.service.AdminService;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Administration", description = "Separate admin auth, metadata-only KPIs, user/connection/report management, analytics, and audit logs")
public class AdminController {

    private final AdminService adminService;

    @PostMapping("/auth/login")
    @Operation(summary = "Administrator login (separate JWT issuer and signing key)")
    public ResponseEntity<ApiResponse<AdminLoginResponse>> login(@Valid @RequestBody AdminLoginRequest req,
                                                                 HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.login(req, clientIp(http))));
    }

    @GetMapping("/overview")
    @Operation(summary = "Get metadata-only operational KPIs (no message content or keys)")
    public ResponseEntity<ApiResponse<DashboardOverviewDto>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(adminService.getOverview()));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<PageResponse<AdminUserRowDto>>> listUsers(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = adminService.listUsers(q, PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @PatchMapping("/users/{userId}/status")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER_ADMIN', 'ADMIN_MODERATOR')")
    public ResponseEntity<ApiResponse<AdminUserRowDto>> updateUserStatus(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserStatusRequest req,
            HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.ok(
                adminService.updateUserStatus(principal.id(), userId, req, clientIp(http))));
    }

    @GetMapping("/connections")
    public ResponseEntity<ApiResponse<PageResponse<ConnectionEdgeDto>>> connections(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var result = adminService.listConnections(PageRequest.of(page, Math.min(size, 200)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @GetMapping("/connections/pending")
    public ResponseEntity<ApiResponse<PageResponse<ConnectionEdgeDto>>> pending(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var result = adminService.listPendingRequests(PageRequest.of(page, Math.min(size, 200)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @GetMapping("/connections/blocked")
    public ResponseEntity<ApiResponse<PageResponse<ConnectionEdgeDto>>> blocked(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var result = adminService.listBlocks(PageRequest.of(page, Math.min(size, 200)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<PageResponse<ReportRowDto>>> reports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = adminService.listReports(status, PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @PatchMapping("/reports/{reportId}")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER_ADMIN', 'ADMIN_MODERATOR')")
    public ResponseEntity<ApiResponse<ReportRowDto>> resolveReport(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID reportId,
            @Valid @RequestBody ResolveReportRequest req,
            HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.ok(
                adminService.resolveReport(principal.id(), reportId, req, clientIp(http))));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<AnalyticsDto>> analytics(@RequestParam(defaultValue = "14") int days) {
        return ResponseEntity.ok(ApiResponse.ok(adminService.getAnalytics(days)));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER_ADMIN', 'ADMIN_ANALYST')")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogDto>>> auditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        var result = adminService.listAuditLogs(PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    private String clientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
