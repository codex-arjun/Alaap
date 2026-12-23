package com.alaap.modules.user.service;

import com.alaap.common.ApiException;
import com.alaap.modules.presence.PresenceService;
import com.alaap.modules.user.dto.UserDtos.*;
import com.alaap.modules.user.entity.*;
import com.alaap.modules.user.entity.UserPrivacySettings.FieldVisibility;
import com.alaap.modules.user.entity.UserPrivacySettings.VisibilityScope;
import com.alaap.modules.user.repository.*;
import com.alaap.security.ConnectionCodeGenerator;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final UserPrivacySettingsRepository privacyRepository;
    private final ConnectionCodeRepository connectionCodeRepository;
    private final UserDeviceKeyRepository deviceKeyRepository;
    private final UserFcmTokenRepository fcmTokenRepository;
    private final UserSessionRepository sessionRepository;
    private final ConnectionCodeGenerator codeGenerator;
    private final PresenceService presenceService;

    @Transactional(readOnly = true)
    public MyProfileDto getMyProfile(UUID userId) {
        User user = getActiveUser(userId);
        UserProfile profile = profileRepository.findByUserId(userId).orElseThrow();
        UserPrivacySettings privacy = getOrDefaultPrivacy(user);
        ConnectionCode code = connectionCodeRepository.findByUserIdAndActiveTrue(userId).orElse(null);

        return new MyProfileDto(
                user.getId(),
                user.getUsername(),
                profile.getFullName(),
                profile.getAge(),
                profile.getGender(),
                profile.getBio(),
                profile.getCountry(),
                profile.getPreferredLanguage(),
                profile.getAvatarUrl(),
                code != null ? code.getCode() : null,
                code != null ? code.getQrToken() : null,
                user.getStatus().name(),
                user.getLastActiveAt(),
                user.getCreatedAt(),
                toPrivacyDto(privacy)
        );
    }

    @Transactional
    public MyProfileDto updateProfile(UUID userId, UpdateProfileRequest req) {
        User user = getActiveUser(userId);
        UserProfile profile = profileRepository.findByUserId(userId).orElseThrow();

        if (req.fullName() != null && !req.fullName().isBlank()) {
            profile.setFullName(req.fullName().trim());
        }
        if (req.age() != null) {
            profile.setAge(req.age());
        }
        if (req.gender() != null && !req.gender().isBlank()) {
            profile.setGender(req.gender().trim());
        }
        if (req.bio() != null) {
            profile.setBio(req.bio().trim());
        }
        if (req.country() != null) {
            profile.setCountry(req.country().trim());
        }
        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) {
            profile.setPreferredLanguage(req.preferredLanguage().trim());
        }
        if (req.avatarUrl() != null) {
            profile.setAvatarUrl(req.avatarUrl().trim().isEmpty() ? null : req.avatarUrl().trim());
        }

        profileRepository.save(profile);
        user.setLastActiveAt(Instant.now());
        userRepository.save(user);
        return getMyProfile(userId);
    }

    @Transactional(readOnly = true)
    public PrivacySettingsDto getPrivacy(UUID userId) {
        User user = getActiveUser(userId);
        return toPrivacyDto(getOrDefaultPrivacy(user));
    }

    @Transactional
    public PrivacySettingsDto updatePrivacy(UUID userId, PrivacySettingsDto req) {
        User user = getActiveUser(userId);
        UserPrivacySettings settings = privacyRepository.findByUserId(userId)
                .orElseGet(() -> UserPrivacySettings.builder().user(user).build());

        if (req.profileVisibility() != null) settings.setProfileVisibility(req.profileVisibility());
        if (req.ageVisibility() != null) settings.setAgeVisibility(req.ageVisibility());
        if (req.genderVisibility() != null) settings.setGenderVisibility(req.genderVisibility());
        if (req.onlineStatusVisibility() != null) settings.setOnlineStatusVisibility(req.onlineStatusVisibility());
        if (req.lastSeenVisibility() != null) settings.setLastSeenVisibility(req.lastSeenVisibility());
        if (req.connectionRequestPolicy() != null) settings.setConnectionRequestPolicy(req.connectionRequestPolicy());
        if (req.callPolicy() != null) settings.setCallPolicy(req.callPolicy());

        privacyRepository.save(settings);
        return toPrivacyDto(settings);
    }

    @Transactional(readOnly = true)
    public ConnectionCodeDto getMyConnectionCode(UUID userId) {
        ConnectionCode code = connectionCodeRepository.findByUserIdAndActiveTrue(userId)
                .orElseThrow(() -> ApiException.notFound("CODE_NOT_FOUND", "No active connection code found"));
        return new ConnectionCodeDto(
                code.getCode(),
                code.getQrToken(),
                "alaap://connect?t=" + code.getQrToken(),
                code.getCreatedAt(),
                code.getRotatedAt()
        );
    }

    @Transactional
    public ConnectionCodeDto rotateConnectionCode(UUID userId) {
        User user = getActiveUser(userId);
        connectionCodeRepository.findByUserIdAndActiveTrue(userId).ifPresent(old -> {
            old.setActive(false);
            old.setRotatedAt(Instant.now());
            connectionCodeRepository.save(old);
        });

        String code;
        do {
            code = codeGenerator.generateConnectionCode();
        } while (connectionCodeRepository.existsByCodeIgnoreCase(code));

        String qrToken;
        do {
            qrToken = codeGenerator.generateQrToken();
        } while (connectionCodeRepository.existsByQrToken(qrToken));

        ConnectionCode created = connectionCodeRepository.save(ConnectionCode.builder()
                .user(user)
                .code(code)
                .qrToken(qrToken)
                .active(true)
                .rotatedAt(Instant.now())
                .build());

        return new ConnectionCodeDto(
                created.getCode(),
                created.getQrToken(),
                "alaap://connect?t=" + created.getQrToken(),
                created.getCreatedAt(),
                created.getRotatedAt()
        );
    }

    @Transactional(readOnly = true)
    public byte[] generateMyQrCodePng(UUID userId, int size) {
        ConnectionCodeDto dto = getMyConnectionCode(userId);
        int boundedSize = Math.max(160, Math.min(size, 640));
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(dto.qrPayload(), BarcodeFormat.QR_CODE, boundedSize, boundedSize);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw ApiException.badRequest("QR_GENERATION_FAILED", "Could not generate QR code image");
        }
    }

    @Transactional(readOnly = true)
    public PublicProfileDto buildPublicProfile(User target, UUID viewerId, boolean isConnected, String connectionStatus) {
        UserProfile profile = profileRepository.findByUserId(target.getId()).orElseThrow();
        UserPrivacySettings privacy = getOrDefaultPrivacy(target);
        boolean isSelf = target.getId().equals(viewerId);

        Integer visibleAge = (isSelf || allowsField(privacy.getAgeVisibility(), isConnected))
                ? profile.getAge() : null;
        String visibleGender = (isSelf || allowsField(privacy.getGenderVisibility(), isConnected))
                ? profile.getGender() : null;
        Boolean visibleOnline = (isSelf || allowsScope(privacy.getOnlineStatusVisibility(), isConnected))
                ? presenceService.isOnline(target.getId()) : null;
        Instant visibleLastSeen = (isSelf || allowsScope(privacy.getLastSeenVisibility(), isConnected))
                ? target.getLastActiveAt() : null;
        String bio = (isSelf || allowsScope(privacy.getProfileVisibility(), isConnected))
                ? profile.getBio() : null;
        String country = (isSelf || allowsScope(privacy.getProfileVisibility(), isConnected))
                ? profile.getCountry() : null;

        return new PublicProfileDto(
                target.getId(),
                target.getUsername(),
                profile.getFullName(),
                visibleAge,
                visibleGender,
                bio,
                country,
                profile.getAvatarUrl(),
                visibleOnline,
                visibleLastSeen,
                connectionStatus
        );
    }

    @Transactional
    public DeviceKeyDto registerDeviceKey(UUID userId, RegisterDeviceKeyRequest req) {
        User user = getActiveUser(userId);
        UserDeviceKey key = deviceKeyRepository.findByUserIdAndKeyId(userId, req.keyId())
                .orElseGet(() -> UserDeviceKey.builder().user(user).keyId(req.keyId()).build());
        key.setDeviceName(req.deviceName());
        key.setAlgorithm(req.algorithm() != null && !req.algorithm().isBlank() ? req.algorithm() : "X25519");
        key.setPublicKey(req.publicKey());
        key.setSignedPrekey(req.signedPrekey());
        key.setActive(true);
        UserDeviceKey saved = deviceKeyRepository.save(key);
        return toDeviceKeyDto(saved);
    }

    @Transactional(readOnly = true)
    public List<DeviceKeyDto> getUserDeviceKeys(UUID userId) {
        return deviceKeyRepository.findByUserIdAndActiveTrue(userId).stream()
                .map(this::toDeviceKeyDto)
                .toList();
    }

    @Transactional
    public void registerFcmToken(UUID userId, RegisterFcmTokenRequest req) {
        User user = getActiveUser(userId);
        UserFcmToken token = fcmTokenRepository.findByToken(req.token().trim())
                .orElseGet(() -> UserFcmToken.builder().token(req.token().trim()).build());
        token.setUser(user);
        token.setPlatform(req.platform());
        token.setActive(true);
        fcmTokenRepository.save(token);
    }

    @Transactional
    public void deleteMyAccount(UUID userId) {
        User user = getActiveUser(userId);
        // Anonymize username so original handle is released while retaining referential integrity
        user.setUsername("deleted_" + user.getId().toString().substring(0, 8));
        user.setStatus(User.UserStatus.DELETED);
        user.setDeletedAt(Instant.now());
        userRepository.save(user);

        profileRepository.findByUserId(userId).ifPresent(p -> {
            p.setFullName("Deleted User");
            p.setBio(null);
            p.setAvatarUrl(null);
            p.setAvatarObjectKey(null);
            profileRepository.save(p);
        });

        connectionCodeRepository.findByUserIdAndActiveTrue(userId).ifPresent(c -> {
            c.setActive(false);
            connectionCodeRepository.save(c);
        });

        sessionRepository.revokeAllForUser(userId);
        presenceService.markOffline(userId);
    }

    public User getActiveUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (user.getStatus() == User.UserStatus.DELETED) {
            throw ApiException.notFound("USER_NOT_FOUND", "User not found");
        }
        return user;
    }

    public UserPrivacySettings getOrDefaultPrivacy(User user) {
        return privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> UserPrivacySettings.builder().user(user).build());
    }

    private boolean allowsField(FieldVisibility v, boolean isConnected) {
        return switch (v) {
            case EVERYONE -> true;
            case CONNECTIONS -> isConnected;
            case PRIVATE -> false;
        };
    }

    private boolean allowsScope(VisibilityScope v, boolean isConnected) {
        return switch (v) {
            case EVERYONE -> true;
            case CONNECTIONS -> isConnected;
            case NOBODY -> false;
        };
    }

    private PrivacySettingsDto toPrivacyDto(UserPrivacySettings s) {
        return new PrivacySettingsDto(
                s.getProfileVisibility(),
                s.getAgeVisibility(),
                s.getGenderVisibility(),
                s.getOnlineStatusVisibility(),
                s.getLastSeenVisibility(),
                s.getConnectionRequestPolicy(),
                s.getCallPolicy()
        );
    }

    private DeviceKeyDto toDeviceKeyDto(UserDeviceKey k) {
        return new DeviceKeyDto(
                k.getId(), k.getUser().getId(), k.getKeyId(), k.getDeviceName(),
                k.getAlgorithm(), k.getPublicKey(), k.getSignedPrekey(), k.getCreatedAt()
        );
    }
}
