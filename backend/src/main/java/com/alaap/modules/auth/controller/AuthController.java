package com.alaap.modules.auth.controller;

import com.alaap.common.ApiResponse;
import com.alaap.modules.auth.dto.AuthDtos.*;
import com.alaap.modules.auth.service.AuthService;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Zero-email/phone identity registration, login, recovery, and sessions")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Register a new user without email or phone number")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request,
                                                              HttpServletRequest http) {
        AuthResponse response = authService.register(request, clientIp(http));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created. Save your recovery codes safely — they are shown only once.", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Login with username and password")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request,
                                                           HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.ok(authService.login(request, clientIp(http))));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue new access token")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshRequest request,
                                                             HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.ok(authService.refresh(request, clientIp(http))));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout current session (or all sessions if no token supplied)")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal AlaapPrincipal principal,
                                                    @RequestBody(required = false) Map<String, String> body) {
        String refreshToken = body != null ? body.get("refreshToken") : null;
        authService.logout(principal.id(), refreshToken);
        return ResponseEntity.ok(ApiResponse.okMessage("Logged out successfully"));
    }

    @PostMapping("/recover")
    @Operation(summary = "Reset password using a one-time recovery code (no email/phone needed)")
    public ResponseEntity<ApiResponse<Void>> recover(@Valid @RequestBody RecoverPasswordRequest request) {
        authService.recoverPassword(request);
        return ResponseEntity.ok(ApiResponse.okMessage("Password reset successfully. Please log in again."));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for authenticated user")
    public ResponseEntity<ApiResponse<Void>> changePassword(@AuthenticationPrincipal AlaapPrincipal principal,
                                                            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(principal.id(), request);
        return ResponseEntity.ok(ApiResponse.okMessage("Password updated. All sessions have been signed out."));
    }

    @PostMapping("/recovery-codes/regenerate")
    @Operation(summary = "Regenerate 8 one-time recovery codes")
    public ResponseEntity<ApiResponse<List<String>>> regenerateRecoveryCodes(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @RequestBody Map<String, String> body) {
        String currentPassword = body.getOrDefault("currentPassword", "");
        return ResponseEntity.ok(ApiResponse.ok(
                "New recovery codes generated. Previous codes are invalidated.",
                authService.regenerateRecoveryCodes(principal.id(), currentPassword)
        ));
    }

    @GetMapping("/sessions")
    @Operation(summary = "List active login sessions")
    public ResponseEntity<ApiResponse<List<SessionDto>>> listSessions(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(authService.listSessions(principal.id())));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @Operation(summary = "Revoke a specific session")
    public ResponseEntity<ApiResponse<Void>> revokeSession(@AuthenticationPrincipal AlaapPrincipal principal,
                                                           @PathVariable UUID sessionId) {
        authService.revokeSession(principal.id(), sessionId);
        return ResponseEntity.ok(ApiResponse.okMessage("Session revoked"));
    }

    private String clientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
