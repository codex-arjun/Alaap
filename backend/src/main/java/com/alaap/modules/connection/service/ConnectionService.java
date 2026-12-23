package com.alaap.modules.connection.service;

import com.alaap.common.ApiException;
import com.alaap.modules.connection.dto.ConnectionDtos.*;
import com.alaap.modules.connection.entity.*;
import com.alaap.modules.connection.entity.ConnectionRequest.Source;
import com.alaap.modules.connection.entity.ConnectionRequest.Status;
import com.alaap.modules.connection.repository.*;
import com.alaap.modules.notification.service.NotificationService;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import com.alaap.modules.user.entity.ConnectionCode;
import com.alaap.modules.user.entity.User;
import com.alaap.modules.user.entity.UserPrivacySettings.ConnectionRequestPolicy;
import com.alaap.modules.user.repository.ConnectionCodeRepository;
import com.alaap.modules.user.repository.UserProfileRepository;
import com.alaap.modules.user.repository.UserRepository;
import com.alaap.modules.user.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ConnectionService {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final ConnectionCodeRepository connectionCodeRepository;
    private final ConnectionRequestRepository requestRepository;
    private final UserConnectionRepository connectionRepository;
    private final BlockedUserRepository blockedRepository;
    private final UserReportRepository reportRepository;
    private final UserProfileService profileService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public PublicProfileDto lookupByQrToken(UUID viewerId, String rawPayload) {
        String token = extractQrToken(rawPayload);
        ConnectionCode cc = connectionCodeRepository.findByQrTokenAndActiveTrue(token)
                .orElseThrow(() -> ApiException.notFound("QR_NOT_FOUND", "Invalid or expired QR code"));
        return buildLookupProfile(viewerId, cc.getUser());
    }

    @Transactional(readOnly = true)
    public PublicProfileDto lookupByConnectionCode(UUID viewerId, String code) {
        ConnectionCode cc = connectionCodeRepository.findByCodeIgnoreCaseAndActiveTrue(code.trim())
                .orElseThrow(() -> ApiException.notFound("CODE_NOT_FOUND", "No active user found for that connection code"));
        return buildLookupProfile(viewerId, cc.getUser());
    }

    @Transactional(readOnly = true)
    public PublicProfileDto lookupByExactUsername(UUID viewerId, String username) {
        User target = userRepository.findByUsernameIgnoreCase(username.trim())
                .filter(u -> u.getStatus() == User.UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "No user found with that exact username"));
        return buildLookupProfile(viewerId, target);
    }

    @Transactional
    public ConnectionRequestDto sendRequest(UUID senderId, SendRequestPayload payload) {
        if (senderId.equals(payload.targetUserId())) {
            throw ApiException.badRequest("SELF_REQUEST", "You cannot send a connection request to yourself");
        }
        User sender = profileService.getActiveUser(senderId);
        User receiver = profileService.getActiveUser(payload.targetUserId());
        if (receiver.getStatus() != User.UserStatus.ACTIVE) {
            throw ApiException.notFound("USER_NOT_FOUND", "Target user is unavailable");
        }
        if (isBlockedEitherWay(senderId, receiver.getId())) {
            throw ApiException.forbidden("USER_BLOCKED", "Unable to send request to this user");
        }

        // Enforce receiver privacy policy
        ConnectionRequestPolicy policy = profileService.getOrDefaultPrivacy(receiver).getConnectionRequestPolicy();
        if (policy == ConnectionRequestPolicy.NOBODY) {
            throw ApiException.forbidden("REQUESTS_DISABLED", "This user is not accepting connection requests");
        }
        if (policy == ConnectionRequestPolicy.CODE_ONLY && payload.source() == Source.USERNAME) {
            throw ApiException.forbidden("CODE_REQUIRED", "This user only accepts requests via QR code or connection code");
        }

        if (areConnected(senderId, receiver.getId())) {
            throw ApiException.conflict("ALREADY_CONNECTED", "You are already connected with this user");
        }
        if (requestRepository.findPendingBetween(senderId, receiver.getId()).isPresent()) {
            throw ApiException.conflict("REQUEST_EXISTS", "A pending connection request already exists");
        }

        ConnectionRequest saved = requestRepository.save(ConnectionRequest.builder()
                .sender(sender)
                .receiver(receiver)
                .source(payload.source())
                .status(Status.PENDING)
                .note(payload.note() != null ? payload.note().trim() : null)
                .build());

        notificationService.notifyUser(
                receiver.getId(),
                "CONNECTION_REQUEST",
                "New connection request",
                "@" + sender.getUsername() + " wants to connect with you",
                Map.of("requestId", saved.getId().toString(), "senderId", sender.getId().toString())
        );

        return toRequestDto(saved, senderId);
    }

    @Transactional(readOnly = true)
    public List<ConnectionRequestDto> getIncomingRequests(UUID userId) {
        return requestRepository.findByReceiverIdAndStatusOrderByCreatedAtDesc(userId, Status.PENDING)
                .stream().map(r -> toRequestDto(r, userId)).toList();
    }

    @Transactional(readOnly = true)
    public List<ConnectionRequestDto> getOutgoingRequests(UUID userId) {
        return requestRepository.findBySenderIdAndStatusOrderByCreatedAtDesc(userId, Status.PENDING)
                .stream().map(r -> toRequestDto(r, userId)).toList();
    }

    @Transactional
    public ConnectionDto acceptRequest(UUID userId, UUID requestId) {
        ConnectionRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Connection request not found"));
        if (!req.getReceiver().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Only the recipient can accept this request");
        }
        if (req.getStatus() != Status.PENDING) {
            throw ApiException.conflict("REQUEST_NOT_PENDING", "This request has already been handled");
        }
        if (isBlockedEitherWay(req.getSender().getId(), req.getReceiver().getId())) {
            throw ApiException.forbidden("USER_BLOCKED", "Cannot accept request from blocked user");
        }

        req.setStatus(Status.ACCEPTED);
        req.setRespondedAt(Instant.now());
        requestRepository.save(req);

        UserConnection conn = createOrReactivateConnection(req.getSender(), req.getReceiver());

        notificationService.notifyUser(
                req.getSender().getId(),
                "CONNECTION_ACCEPTED",
                "Connection accepted",
                "@" + req.getReceiver().getUsername() + " accepted your connection request",
                Map.of("connectionId", conn.getId().toString(), "userId", req.getReceiver().getId().toString())
        );

        PublicProfileDto otherProfile = profileService.buildPublicProfile(req.getSender(), userId, true, "CONNECTED");
        return new ConnectionDto(conn.getId(), otherProfile, conn.getCreatedAt());
    }

    @Transactional
    public void rejectRequest(UUID userId, UUID requestId) {
        ConnectionRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Connection request not found"));
        if (!req.getReceiver().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Only the recipient can reject this request");
        }
        if (req.getStatus() != Status.PENDING) {
            throw ApiException.conflict("REQUEST_NOT_PENDING", "This request is no longer pending");
        }
        req.setStatus(Status.REJECTED);
        req.setRespondedAt(Instant.now());
        requestRepository.save(req);
    }

    @Transactional
    public void cancelRequest(UUID userId, UUID requestId) {
        ConnectionRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Connection request not found"));
        if (!req.getSender().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Only the sender can cancel this request");
        }
        if (req.getStatus() != Status.PENDING) {
            throw ApiException.conflict("REQUEST_NOT_PENDING", "This request is no longer pending");
        }
        req.setStatus(Status.CANCELLED);
        req.setRespondedAt(Instant.now());
        requestRepository.save(req);
    }

    @Transactional(readOnly = true)
    public List<ConnectionDto> listConnections(UUID userId) {
        return connectionRepository.findActiveForUser(userId).stream()
                .map(c -> {
                    User other = c.getUserA().getId().equals(userId) ? c.getUserB() : c.getUserA();
                    PublicProfileDto p = profileService.buildPublicProfile(other, userId, true, "CONNECTED");
                    return new ConnectionDto(c.getId(), p, c.getCreatedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Set<UUID> getConnectedUserIds(UUID userId) {
        Set<UUID> ids = new HashSet<>();
        for (UserConnection c : connectionRepository.findActiveForUser(userId)) {
            ids.add(c.getUserA().getId().equals(userId) ? c.getUserB().getId() : c.getUserA().getId());
        }
        return ids;
    }

    @Transactional
    public void removeConnection(UUID userId, UUID otherUserId) {
        UUID[] pair = canonicalPair(userId, otherUserId);
        connectionRepository.findByUserAIdAndUserBId(pair[0], pair[1]).ifPresent(conn -> {
            conn.setStatus(UserConnection.Status.REMOVED);
            connectionRepository.save(conn);
        });
    }

    @Transactional
    public void blockUser(UUID blockerId, UUID blockedId, BlockUserRequest req) {
        if (blockerId.equals(blockedId)) {
            throw ApiException.badRequest("SELF_BLOCK", "You cannot block yourself");
        }
        User blocker = profileService.getActiveUser(blockerId);
        User blocked = profileService.getActiveUser(blockedId);
        if (!blockedRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            blockedRepository.save(BlockedUser.builder()
                    .blocker(blocker)
                    .blocked(blocked)
                    .reason(req != null ? req.reason() : null)
                    .build());
        }
        removeConnection(blockerId, blockedId);
        requestRepository.findPendingBetween(blockerId, blockedId).ifPresent(r -> {
            r.setStatus(Status.CANCELLED);
            r.setRespondedAt(Instant.now());
            requestRepository.save(r);
        });
    }

    @Transactional
    public void unblockUser(UUID blockerId, UUID blockedId) {
        blockedRepository.findByBlockerIdAndBlockedId(blockerId, blockedId)
                .ifPresent(blockedRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<BlockedUserDto> listBlocked(UUID blockerId) {
        return blockedRepository.findByBlockerIdOrderByCreatedAtDesc(blockerId).stream()
                .map(b -> {
                    var p = profileRepository.findByUserId(b.getBlocked().getId()).orElse(null);
                    return new BlockedUserDto(
                            b.getBlocked().getId(),
                            b.getBlocked().getUsername(),
                            p != null ? p.getFullName() : b.getBlocked().getUsername(),
                            p != null ? p.getAvatarUrl() : null,
                            b.getReason(),
                            b.getCreatedAt()
                    );
                })
                .toList();
    }

    @Transactional
    public UUID reportUser(UUID reporterId, ReportUserRequest req) {
        if (reporterId.equals(req.reportedUserId())) {
            throw ApiException.badRequest("SELF_REPORT", "You cannot report yourself");
        }
        User reporter = profileService.getActiveUser(reporterId);
        User reported = profileService.getActiveUser(req.reportedUserId());
        UserReport saved = reportRepository.save(UserReport.builder()
                .reporter(reporter)
                .reportedUser(reported)
                .reason(req.reason().trim())
                .details(req.details() != null ? req.details().trim() : null)
                .status(UserReport.Status.OPEN)
                .build());
        return saved.getId();
    }

    public boolean areConnected(UUID u1, UUID u2) {
        UUID[] pair = canonicalPair(u1, u2);
        return connectionRepository.findByUserAIdAndUserBId(pair[0], pair[1])
                .map(c -> c.getStatus() == UserConnection.Status.ACTIVE)
                .orElse(false);
    }

    public boolean isBlockedEitherWay(UUID u1, UUID u2) {
        return blockedRepository.existsByBlockerIdAndBlockedId(u1, u2)
                || blockedRepository.existsByBlockerIdAndBlockedId(u2, u1);
    }

    private UserConnection createOrReactivateConnection(User u1, User u2) {
        boolean u1First = u1.getId().compareTo(u2.getId()) < 0;
        User a = u1First ? u1 : u2;
        User b = u1First ? u2 : u1;

        return connectionRepository.findByUserAIdAndUserBId(a.getId(), b.getId())
                .map(existing -> {
                    existing.setStatus(UserConnection.Status.ACTIVE);
                    return connectionRepository.save(existing);
                })
                .orElseGet(() -> connectionRepository.save(UserConnection.builder()
                        .userA(a)
                        .userB(b)
                        .status(UserConnection.Status.ACTIVE)
                        .build()));
    }

    private PublicProfileDto buildLookupProfile(UUID viewerId, User target) {
        if (target.getStatus() != User.UserStatus.ACTIVE) {
            throw ApiException.notFound("USER_NOT_FOUND", "User not found");
        }
        if (isBlockedEitherWay(viewerId, target.getId())) {
            throw ApiException.notFound("USER_NOT_FOUND", "User not found");
        }
        boolean connected = areConnected(viewerId, target.getId());
        String status = resolveStatus(viewerId, target.getId(), connected);
        return profileService.buildPublicProfile(target, viewerId, connected, status);
    }

    private String resolveStatus(UUID viewerId, UUID targetId, boolean connected) {
        if (viewerId.equals(targetId)) return "SELF";
        if (connected) return "CONNECTED";
        return requestRepository.findPendingBetween(viewerId, targetId)
                .map(r -> r.getSender().getId().equals(viewerId) ? "PENDING_OUTGOING" : "PENDING_INCOMING")
                .orElse("NONE");
    }

    private ConnectionRequestDto toRequestDto(ConnectionRequest r, UUID viewerId) {
        return new ConnectionRequestDto(
                r.getId(),
                profileService.buildPublicProfile(r.getSender(), viewerId, false,
                        r.getSender().getId().equals(viewerId) ? "SELF" : "PENDING_INCOMING"),
                profileService.buildPublicProfile(r.getReceiver(), viewerId, false,
                        r.getReceiver().getId().equals(viewerId) ? "SELF" : "PENDING_OUTGOING"),
                r.getSource(),
                r.getStatus(),
                r.getNote(),
                r.getCreatedAt(),
                r.getRespondedAt()
        );
    }

    public static UUID[] canonicalPair(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? new UUID[]{a, b} : new UUID[]{b, a};
    }

    private String extractQrToken(String raw) {
        String trimmed = raw.trim();
        int idx = trimmed.indexOf("t=");
        if (idx >= 0) {
            String after = trimmed.substring(idx + 2);
            int amp = after.indexOf('&');
            return amp >= 0 ? after.substring(0, amp) : after;
        }
        return trimmed;
    }
}
