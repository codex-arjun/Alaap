package com.alaap.modules.calling.controller;

import com.alaap.common.ApiResponse;
import com.alaap.common.PageResponse;
import com.alaap.modules.calling.service.CallService;
import com.alaap.modules.calling.service.CallService.*;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/calls")
@RequiredArgsConstructor
@Tag(name = "Calling & WebRTC", description = "WebRTC signaling, ephemeral STUN/TURN credentials, and call history")
public class CallController {

    private final CallService callService;

    @GetMapping("/ice-servers")
    @Operation(summary = "Get STUN and time-limited TURN credentials for WebRTC")
    public ResponseEntity<ApiResponse<List<IceServerConfig>>> iceServers(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(callService.buildIceServers(principal.id())));
    }

    @PostMapping
    @Operation(summary = "Initiate a 1:1 voice or video call")
    public ResponseEntity<ApiResponse<CallDto>> initiate(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody InitiateCallRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(callService.initiateCall(principal.id(), req)));
    }

    @PostMapping("/signal")
    @Operation(summary = "REST fallback for WebRTC SDP/ICE signaling")
    public ResponseEntity<ApiResponse<Void>> signalRest(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody SignalMessage msg) {
        callService.relaySignal(principal.id(), msg);
        return ResponseEntity.ok(ApiResponse.okMessage("Signal relayed"));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<PageResponse<CallDto>>> history(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        var result = callService.getCallHistory(principal.id(), PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @MessageMapping("/call.signal")
    public void handleSignalWs(@Payload SignalMessage msg, Authentication auth) {
        AlaapPrincipal principal = (AlaapPrincipal) auth.getPrincipal();
        callService.relaySignal(principal.id(), msg);
    }
}
