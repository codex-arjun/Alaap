package com.alaap.modules.calling.service;

import java.util.UUID;

/**
 * Pluggable SFU (Selective Forwarding Unit) media server contract for future group
 * voice and video calls (e.g., LiveKit or mediasoup).
 *
 * 1:1 calls use CallRecord.Topology.P2P with WebRTC + coturn directly.
 * Group calls can switch to CallRecord.Topology.SFU by providing an enabled implementation
 * of this interface without changing mobile signaling contracts.
 */
public interface SfuMediaService {

    boolean isEnabled();

    SfuJoinToken createRoomJoinToken(UUID callId, UUID userId, String displayName, boolean publishVideo);

    void closeRoom(UUID callId);

    record SfuJoinToken(
            String provider,
            String serverUrl,
            String roomName,
            String accessToken,
            long expiresAtEpochSeconds
    ) {}
}
