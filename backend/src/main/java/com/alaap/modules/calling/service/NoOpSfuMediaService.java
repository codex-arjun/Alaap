package com.alaap.modules.calling.service;

import com.alaap.common.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Default SFU implementation when no external LiveKit/mediasoup SFU is configured.
 * Keeps P2P 1:1 calling active and provides a clean extension point for Phase 2 group calling.
 */
@Slf4j
@Service
public class NoOpSfuMediaService implements SfuMediaService {

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public SfuJoinToken createRoomJoinToken(UUID callId, UUID userId, String displayName, boolean publishVideo) {
        throw ApiException.badRequest(
                "SFU_NOT_CONFIGURED",
                "Group SFU media server is not enabled. Configure LiveKit or mediasoup to enable SFU group calls."
        );
    }

    @Override
    public void closeRoom(UUID callId) {
        log.debug("SFU disabled; no room to close for call {}", callId);
    }
}
