package com.alaap.modules.connection.controller;

import com.alaap.common.ApiResponse;
import com.alaap.modules.connection.dto.ConnectionDtos.*;
import com.alaap.modules.connection.service.ConnectionService;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@RequestMapping("/api/v1/connections")
@RequiredArgsConstructor
@Tag(name = "Connections", description = "QR/code/username discovery, connection requests, block & report")
public class ConnectionController {

    private final ConnectionService connectionService;

    @GetMapping("/lookup/qr")
    @Operation(summary = "Resolve a public profile by scanned QR token or alaap:// payload")
    public ResponseEntity<ApiResponse<PublicProfileDto>> lookupQr(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @RequestParam("token") String token) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.lookupByQrToken(principal.id(), token)));
    }

    @GetMapping("/lookup/code/{code}")
    @Operation(summary = "Resolve a public profile by human-readable connection code")
    public ResponseEntity<ApiResponse<PublicProfileDto>> lookupCode(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.lookupByConnectionCode(principal.id(), code)));
    }

    @GetMapping("/lookup/username/{username}")
    @Operation(summary = "Search for a public profile by exact username")
    public ResponseEntity<ApiResponse<PublicProfileDto>> lookupUsername(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable String username) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.lookupByExactUsername(principal.id(), username)));
    }

    @PostMapping("/requests")
    @Operation(summary = "Send a connection request")
    public ResponseEntity<ApiResponse<ConnectionRequestDto>> sendRequest(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody SendRequestPayload payload) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(connectionService.sendRequest(principal.id(), payload)));
    }

    @GetMapping("/requests/incoming")
    public ResponseEntity<ApiResponse<List<ConnectionRequestDto>>> incoming(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.getIncomingRequests(principal.id())));
    }

    @GetMapping("/requests/outgoing")
    public ResponseEntity<ApiResponse<List<ConnectionRequestDto>>> outgoing(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.getOutgoingRequests(principal.id())));
    }

    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<ApiResponse<ConnectionDto>> accept(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.acceptRequest(principal.id(), requestId)));
    }

    @PostMapping("/requests/{requestId}/reject")
    public ResponseEntity<ApiResponse<Void>> reject(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID requestId) {
        connectionService.rejectRequest(principal.id(), requestId);
        return ResponseEntity.ok(ApiResponse.okMessage("Request rejected"));
    }

    @DeleteMapping("/requests/{requestId}")
    public ResponseEntity<ApiResponse<Void>> cancel(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID requestId) {
        connectionService.cancelRequest(principal.id(), requestId);
        return ResponseEntity.ok(ApiResponse.okMessage("Request cancelled"));
    }

    @GetMapping
    @Operation(summary = "List accepted connections")
    public ResponseEntity<ApiResponse<List<ConnectionDto>>> listConnections(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.listConnections(principal.id())));
    }

    @DeleteMapping("/{otherUserId}")
    @Operation(summary = "Remove an accepted connection")
    public ResponseEntity<ApiResponse<Void>> removeConnection(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID otherUserId) {
        connectionService.removeConnection(principal.id(), otherUserId);
        return ResponseEntity.ok(ApiResponse.okMessage("Connection removed"));
    }

    @PostMapping("/block/{targetUserId}")
    @Operation(summary = "Block a user")
    public ResponseEntity<ApiResponse<Void>> block(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID targetUserId,
            @RequestBody(required = false) BlockUserRequest req) {
        connectionService.blockUser(principal.id(), targetUserId, req);
        return ResponseEntity.ok(ApiResponse.okMessage("User blocked"));
    }

    @DeleteMapping("/block/{targetUserId}")
    @Operation(summary = "Unblock a user")
    public ResponseEntity<ApiResponse<Void>> unblock(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID targetUserId) {
        connectionService.unblockUser(principal.id(), targetUserId);
        return ResponseEntity.ok(ApiResponse.okMessage("User unblocked"));
    }

    @GetMapping("/blocked")
    public ResponseEntity<ApiResponse<List<BlockedUserDto>>> listBlocked(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(connectionService.listBlocked(principal.id())));
    }

    @PostMapping("/reports")
    @Operation(summary = "Report a user for review by moderators")
    public ResponseEntity<ApiResponse<Map<String, UUID>>> report(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody ReportUserRequest req) {
        UUID reportId = connectionService.reportUser(principal.id(), req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Report submitted", Map.of("reportId", reportId)));
    }
}
