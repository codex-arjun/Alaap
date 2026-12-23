package com.alaap.modules.calling.service;

import com.alaap.common.ApiException;
import com.alaap.config.WebRtcProperties;
import com.alaap.modules.calling.entity.CallParticipant;
import com.alaap.modules.calling.entity.CallRecord;
import com.alaap.modules.calling.entity.CallRecord.CallType;
import com.alaap.modules.calling.entity.CallRecord.Status;
import com.alaap.modules.calling.entity.CallRecord.Topology;
import com.alaap.modules.calling.repository.CallParticipantRepository;
import com.alaap.modules.calling.repository.CallRecordRepository;
import com.alaap.modules.connection.service.ConnectionService;
import com.alaap.modules.notification.service.NotificationService;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import com.alaap.modules.user.entity.User;
import com.alaap.modules.user.entity.UserPrivacySettings.CallPolicy;
import com.alaap.modules.user.service.UserProfileService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CallService {

    private final CallRecordRepository callRepository;
    private final CallParticipantRepository participantRepository;
    private final ConnectionService connectionService;
    private final UserProfileService profileService;
    private final NotificationService notificationService;
    private final SimpMessagingTemplate messagingTemplate;
    private final WebRtcProperties webRtcProperties;

    public record InitiateCallRequest(
            @NotNull UUID calleeId,
            @NotNull CallType callType,
            UUID conversationId
    ) {}

    public record SignalMessage(
            @NotNull UUID callId,
            @NotNull UUID targetUserId,
            @NotNull String signalType, // OFFER | ANSWER | ICE_CANDIDATE | ACCEPT | REJECT | END | MUTE | VIDEO_TOGGLE
            Object payload
    ) {}

    public record IceServerConfig(
            List<String> urls,
            String username,
            String credential
    ) {}

    public record CallDto(
            UUID id,
            UUID conversationId,
            UUID initiatorId,
            PublicProfileDto peer,
            CallType callType,
            Topology topology,
            Status status,
            Instant startedAt,
            Instant answeredAt,
            Instant endedAt,
            int durationSeconds
    ) {}

    public List<IceServerConfig> buildIceServers(UUID userId) {
        List<IceServerConfig> servers = new ArrayList<>();
        if (webRtcProperties.stunUrls() != null && !webRtcProperties.stunUrls().isBlank()) {
            List<String> stuns = Arrays.stream(webRtcProperties.stunUrls().split(","))
                    .map(String::trim).filter(s -> !s.isBlank()).toList();
            if (!stuns.isEmpty()) {
                servers.add(new IceServerConfig(stuns, null, null));
            }
        }
        if (webRtcProperties.turnUrls() != null && !webRtcProperties.turnUrls().isBlank()
                && webRtcProperties.turnSharedSecret() != null && !webRtcProperties.turnSharedSecret().isBlank()) {
            long ttl = webRtcProperties.turnCredentialTtlSeconds() > 0 ? webRtcProperties.turnCredentialTtlSeconds() : 3600;
            long expiry = Instant.now().getEpochSecond() + ttl;
            String username = expiry + ":" + userId;
            String credential = hmacSha1Base64(username, webRtcProperties.turnSharedSecret());
            List<String> turns = Arrays.stream(webRtcProperties.turnUrls().split(","))
                    .map(String::trim).filter(s -> !s.isBlank()).toList();
            servers.add(new IceServerConfig(turns, username, credential));
        }
        return servers;
    }

    @Transactional
    public CallDto initiateCall(UUID callerId, InitiateCallRequest req) {
        if (callerId.equals(req.calleeId())) {
            throw ApiException.badRequest("SELF_CALL", "You cannot call yourself");
        }
        if (connectionService.isBlockedEitherWay(callerId, req.calleeId())) {
            throw ApiException.forbidden("USER_BLOCKED", "Cannot call a blocked user");
        }
        if (!connectionService.areConnected(callerId, req.calleeId())) {
            throw ApiException.forbidden("NOT_CONNECTED", "Only accepted connections can call each other");
        }
        User callee = profileService.getActiveUser(req.calleeId());
        CallPolicy policy = profileService.getOrDefaultPrivacy(callee).getCallPolicy();
        if (policy == CallPolicy.NOBODY) {
            throw ApiException.forbidden("CALLS_DISABLED", "This user is not accepting calls");
        }

        User caller = profileService.getActiveUser(callerId);
        CallRecord call = callRepository.save(CallRecord.builder()
                .conversationId(req.conversationId())
                .initiator(caller)
                .callType(req.callType())
                .topology(Topology.P2P)
                .status(Status.RINGING)
                .build());

        participantRepository.save(CallParticipant.builder()
                .call(call).user(caller).status(CallParticipant.Status.JOINED).joinedAt(Instant.now()).build());
        participantRepository.save(CallParticipant.builder()
                .call(call).user(callee).status(CallParticipant.Status.INVITED).build());

        PublicProfileDto callerProfile = profileService.buildPublicProfile(caller, req.calleeId(), true, "CONNECTED");
        messagingTemplate.convertAndSendToUser(req.calleeId().toString(), "/queue/call", Map.of(
                "signalType", "INCOMING_CALL",
                "callId", call.getId().toString(),
                "callType", req.callType().name(),
                "topology", call.getTopology().name(),
                "caller", callerProfile,
                "timestamp", Instant.now().toString()
        ));

        notificationService.notifyUser(
                req.calleeId(),
                req.callType() == CallType.VIDEO ? "INCOMING_VIDEO_CALL" : "INCOMING_VOICE_CALL",
                "Incoming " + req.callType().name().toLowerCase() + " call",
                "@" + caller.getUsername() + " is calling you",
                Map.of("callId", call.getId().toString(), "callType", req.callType().name())
        );

        PublicProfileDto calleeProfile = profileService.buildPublicProfile(callee, callerId, true, "CONNECTED");
        return toCallDto(call, calleeProfile);
    }

    @Transactional
    public void relaySignal(UUID senderId, SignalMessage msg) {
        CallRecord call = callRepository.findById(msg.callId())
                .orElseThrow(() -> ApiException.notFound("CALL_NOT_FOUND", "Call not found"));
        participantRepository.findByCallIdAndUserId(call.getId(), senderId)
                .orElseThrow(() -> ApiException.forbidden("NOT_PARTICIPANT", "Not a participant in this call"));

        Instant now = Instant.now();
        switch (msg.signalType().toUpperCase()) {
            case "ACCEPT" -> {
                call.setStatus(Status.ACTIVE);
                call.setAnsweredAt(now);
                callRepository.save(call);
                participantRepository.findByCallIdAndUserId(call.getId(), senderId).ifPresent(p -> {
                    p.setStatus(CallParticipant.Status.JOINED);
                    p.setJoinedAt(now);
                    participantRepository.save(p);
                });
            }
            case "REJECT" -> {
                call.setStatus(Status.REJECTED);
                call.setEndedAt(now);
                callRepository.save(call);
                participantRepository.findByCallIdAndUserId(call.getId(), senderId).ifPresent(p -> {
                    p.setStatus(CallParticipant.Status.DECLINED);
                    p.setLeftAt(now);
                    participantRepository.save(p);
                });
            }
            case "END" -> {
                if (call.getStatus() == Status.RINGING) {
                    call.setStatus(Status.MISSED);
                    notificationService.notifyUser(
                            msg.targetUserId(),
                            "MISSED_CALL",
                            "Missed " + call.getCallType().name().toLowerCase() + " call",
                            "You missed a call from @" + call.getInitiator().getUsername(),
                            Map.of("callId", call.getId().toString())
                    );
                } else if (call.getStatus() == Status.ACTIVE) {
                    call.setStatus(Status.ENDED);
                    if (call.getAnsweredAt() != null) {
                        call.setDurationSeconds((int) Math.max(0, Duration.between(call.getAnsweredAt(), now).getSeconds()));
                    }
                }
                call.setEndedAt(now);
                callRepository.save(call);
                participantRepository.findByCallIdAndUserId(call.getId(), senderId).ifPresent(p -> {
                    p.setStatus(CallParticipant.Status.LEFT);
                    p.setLeftAt(now);
                    participantRepository.save(p);
                });
            }
            default -> {
                // OFFER, ANSWER, ICE_CANDIDATE, MUTE, VIDEO_TOGGLE relayed untouched
            }
        }

        Map<String, Object> outbound = new HashMap<>();
        outbound.put("callId", call.getId().toString());
        outbound.put("fromUserId", senderId.toString());
        outbound.put("signalType", msg.signalType().toUpperCase());
        outbound.put("payload", msg.payload());
        outbound.put("timestamp", now.toString());
        messagingTemplate.convertAndSendToUser(msg.targetUserId().toString(), "/queue/call", outbound);
    }

    @Transactional(readOnly = true)
    public Page<CallDto> getCallHistory(UUID userId, Pageable pageable) {
        return participantRepository.findHistoryForUser(userId, pageable).map(cp -> {
            CallRecord c = cp.getCall();
            User peer = participantRepository.findByCallId(c.getId()).stream()
                    .map(CallParticipant::getUser)
                    .filter(u -> !u.getId().equals(userId))
                    .findFirst()
                    .orElse(c.getInitiator());
            PublicProfileDto peerProfile = profileService.buildPublicProfile(peer, userId,
                    connectionService.areConnected(userId, peer.getId()), "CONNECTED");
            return toCallDto(c, peerProfile);
        });
    }

    private CallDto toCallDto(CallRecord c, PublicProfileDto peer) {
        return new CallDto(
                c.getId(), c.getConversationId(), c.getInitiator().getId(), peer,
                c.getCallType(), c.getTopology(), c.getStatus(),
                c.getStartedAt(), c.getAnsweredAt(), c.getEndedAt(), c.getDurationSeconds()
        );
    }

    private String hmacSha1Base64(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            return Base64.getEncoder().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not compute TURN credential HMAC", ex);
        }
    }
}
