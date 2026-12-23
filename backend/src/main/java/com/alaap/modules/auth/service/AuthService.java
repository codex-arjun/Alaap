package com.alaap.modules.auth.service;

import com.alaap.common.ApiException;
import com.alaap.modules.auth.dto.AuthDtos.*;
import com.alaap.modules.user.entity.*;
import com.alaap.modules.user.repository.*;
import com.alaap.security.ConnectionCodeGenerator;
import com.alaap.security.CryptoUtils;
import com.alaap.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final UserProfileRepository profileRepository;
    private final UserPrivacySettingsRepository privacyRepository;
    private final UserSessionRepository sessionRepository;
    private final ConnectionCodeRepository connectionCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConnectionCodeGenerator codeGenerator;
    private final JwtService jwtService;

    @Value("${alaap.security.login.max-failed-attempts:5}")
    private int maxFailedAttempts;

    @Value("${alaap.security.login.lock-duration-minutes:15}")
    private int lockDurationMinutes;

    @Transactional
    public AuthResponse register(RegisterRequest req, String clientIp) {
        String normalizedUsername = req.username().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw ApiException.conflict("USERNAME_TAKEN", "Username is already taken");
        }

        User user = userRepository.save(User.builder()
                .username(normalizedUsername)
                .status(User.UserStatus.ACTIVE)
                .build());

        // Generate 8 one-time recovery codes (returned ONCE; stored strictly hashed)
        List<String> rawRecoveryCodes = codeGenerator.generateRecoveryCodes(8);
        List<String> hashedRecoveryCodes = rawRecoveryCodes.stream()
                .map(code -> passwordEncoder.encode(normalizeRecoveryCode(code)))
                .toList();

        credentialRepository.save(UserCredential.builder()
                .user(user)
                .passwordHash(passwordEncoder.encode(req.password()))
                .recoveryCodeHashes(new ArrayList<>(hashedRecoveryCodes))
                .build());

        UserProfile profile = profileRepository.save(UserProfile.builder()
                .user(user)
                .fullName(req.fullName().trim())
                .age(req.age())
                .gender(req.gender().trim())
                .bio(req.bio() != null ? req.bio().trim() : null)
                .country(req.country() != null ? req.country().trim() : null)
                .preferredLanguage(req.preferredLanguage() != null && !req.preferredLanguage().isBlank()
                        ? req.preferredLanguage().trim() : "en")
                .build());

        privacyRepository.save(UserPrivacySettings.builder()
                .user(user)
                .ageVisibility(UserPrivacySettings.FieldVisibility.PRIVATE)
                .genderVisibility(UserPrivacySettings.FieldVisibility.PRIVATE)
                .build());

        ConnectionCode connectionCode = createUniqueConnectionCode(user);

        return issueTokens(user, profile, connectionCode, req.deviceName(), req.devicePlatform(), clientIp, rawRecoveryCodes);
    }

    @Transactional
    public AuthResponse login(LoginRequest req, String clientIp) {
        String normalizedUsername = req.username().trim().toLowerCase();
        User user = userRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password"));

        if (user.getStatus() == User.UserStatus.SUSPENDED) {
            throw ApiException.forbidden("ACCOUNT_SUSPENDED", "This account has been suspended");
        }
        if (user.getStatus() == User.UserStatus.DELETED) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password");
        }

        UserCredential credential = credentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password"));

        Instant now = Instant.now();
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(now)) {
            throw ApiException.tooManyRequests("ACCOUNT_LOCKED",
                    "Account temporarily locked due to repeated failed attempts. Please try again later.");
        }

        if (!passwordEncoder.matches(req.password(), credential.getPasswordHash())) {
            int attempts = credential.getFailedLoginAttempts() + 1;
            credential.setFailedLoginAttempts(attempts);
            if (attempts >= maxFailedAttempts) {
                credential.setLockedUntil(now.plus(lockDurationMinutes, ChronoUnit.MINUTES));
            }
            credentialRepository.save(credential);
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password");
        }

        credential.setFailedLoginAttempts(0);
        credential.setLockedUntil(null);
        credentialRepository.save(credential);

        user.setLastActiveAt(now);
        userRepository.save(user);

        UserProfile profile = profileRepository.findByUserId(user.getId()).orElseThrow();
        ConnectionCode code = connectionCodeRepository.findByUserIdAndActiveTrue(user.getId())
                .orElseGet(() -> createUniqueConnectionCode(user));

        return issueTokens(user, profile, code, req.deviceName(), req.devicePlatform(), clientIp, null);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest req, String clientIp) {
        String tokenHash = CryptoUtils.sha256Hex(req.refreshToken().trim());
        UserSession session = sessionRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Invalid refresh token"));

        if (session.isRevoked() || session.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token expired or revoked");
        }

        User user = session.getUser();
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            session.setRevoked(true);
            sessionRepository.save(session);
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Account is not active");
        }

        // Rotate refresh token
        String newRawRefresh = CryptoUtils.randomTokenBase64Url(48);
        session.setRefreshTokenHash(CryptoUtils.sha256Hex(newRawRefresh));
        session.setLastUsedAt(Instant.now());
        session.setExpiresAt(Instant.now().plusSeconds(jwtService.getRefreshTtlSeconds()));
        if (clientIp != null) {
            session.setIpHash(CryptoUtils.sha256Hex(clientIp));
        }
        sessionRepository.save(session);

        String accessToken = jwtService.generateUserAccessToken(user.getId(), user.getUsername(), session.getId());
        UserProfile profile = profileRepository.findByUserId(user.getId()).orElseThrow();
        ConnectionCode code = connectionCodeRepository.findByUserIdAndActiveTrue(user.getId())
                .orElseGet(() -> createUniqueConnectionCode(user));

        return new AuthResponse(
                accessToken,
                newRawRefresh,
                "Bearer",
                jwtService.getAccessTtlSeconds(),
                toSummary(user, profile, code),
                null
        );
    }

    @Transactional
    public void logout(UUID userId, String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            sessionRepository.revokeAllForUser(userId);
            return;
        }
        sessionRepository.findByRefreshTokenHash(CryptoUtils.sha256Hex(refreshToken.trim()))
                .ifPresent(session -> {
                    if (session.getUser().getId().equals(userId)) {
                        session.setRevoked(true);
                        sessionRepository.save(session);
                    }
                });
    }

    @Transactional
    public void recoverPassword(RecoverPasswordRequest req) {
        String normalizedUsername = req.username().trim().toLowerCase();
        User user = userRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_RECOVERY", "Invalid username or recovery code"));

        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Account cannot be recovered in current status");
        }

        UserCredential credential = credentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> ApiException.unauthorized("INVALID_RECOVERY", "Invalid username or recovery code"));

        String normalizedCode = normalizeRecoveryCode(req.recoveryCode());
        List<String> hashes = new ArrayList<>(credential.getRecoveryCodeHashes());
        int matchedIndex = -1;
        for (int i = 0; i < hashes.size(); i++) {
            if (passwordEncoder.matches(normalizedCode, hashes.get(i))) {
                matchedIndex = i;
                break;
            }
        }

        if (matchedIndex < 0) {
            throw ApiException.unauthorized("INVALID_RECOVERY", "Invalid username or recovery code");
        }

        // Consume one-time recovery code and revoke all existing sessions
        hashes.remove(matchedIndex);
        credential.setRecoveryCodeHashes(hashes);
        credential.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        credential.setFailedLoginAttempts(0);
        credential.setLockedUntil(null);
        credential.setPasswordChangedAt(Instant.now());
        credentialRepository.save(credential);

        sessionRepository.revokeAllForUser(user.getId());
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req) {
        UserCredential credential = credentialRepository.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));

        if (!passwordEncoder.matches(req.currentPassword(), credential.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "Current password is incorrect");
        }

        credential.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        credential.setPasswordChangedAt(Instant.now());
        credentialRepository.save(credential);
        sessionRepository.revokeAllForUser(userId);
    }

    @Transactional
    public List<String> regenerateRecoveryCodes(UUID userId, String currentPassword) {
        UserCredential credential = credentialRepository.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "Current password is incorrect");
        }
        List<String> raw = codeGenerator.generateRecoveryCodes(8);
        List<String> hashed = raw.stream()
                .map(c -> passwordEncoder.encode(normalizeRecoveryCode(c)))
                .toList();
        credential.setRecoveryCodeHashes(new ArrayList<>(hashed));
        credentialRepository.save(credential);
        return raw;
    }

    @Transactional(readOnly = true)
    public List<SessionDto> listSessions(UUID userId) {
        return sessionRepository
                .findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByLastUsedAtDesc(userId, Instant.now())
                .stream()
                .map(s -> new SessionDto(
                        s.getId(), s.getDeviceName(), s.getDevicePlatform(),
                        s.isRevoked(), s.getLastUsedAt(), s.getExpiresAt(), s.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        UserSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Session not found"));
        if (!session.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Cannot revoke another user's session");
        }
        session.setRevoked(true);
        sessionRepository.save(session);
    }

    public ConnectionCode createUniqueConnectionCode(User user) {
        String code;
        do {
            code = codeGenerator.generateConnectionCode();
        } while (connectionCodeRepository.existsByCodeIgnoreCase(code));

        String qrToken;
        do {
            qrToken = codeGenerator.generateQrToken();
        } while (connectionCodeRepository.existsByQrToken(qrToken));

        return connectionCodeRepository.save(ConnectionCode.builder()
                .user(user)
                .code(code)
                .qrToken(qrToken)
                .active(true)
                .build());
    }

    private AuthResponse issueTokens(User user,
                                     UserProfile profile,
                                     ConnectionCode code,
                                     String deviceName,
                                     String devicePlatform,
                                     String clientIp,
                                     List<String> recoveryCodes) {
        String rawRefresh = CryptoUtils.randomTokenBase64Url(48);
        UserSession session = sessionRepository.save(UserSession.builder()
                .user(user)
                .refreshTokenHash(CryptoUtils.sha256Hex(rawRefresh))
                .deviceName(deviceName != null ? deviceName : "Unknown Device")
                .devicePlatform(devicePlatform != null ? devicePlatform : "UNKNOWN")
                .ipHash(clientIp != null ? CryptoUtils.sha256Hex(clientIp) : null)
                .expiresAt(Instant.now().plusSeconds(jwtService.getRefreshTtlSeconds()))
                .build());

        String accessToken = jwtService.generateUserAccessToken(user.getId(), user.getUsername(), session.getId());
        return new AuthResponse(
                accessToken,
                rawRefresh,
                "Bearer",
                jwtService.getAccessTtlSeconds(),
                toSummary(user, profile, code),
                recoveryCodes
        );
    }

    private AuthUserSummary toSummary(User user, UserProfile profile, ConnectionCode code) {
        return new AuthUserSummary(
                user.getId(),
                user.getUsername(),
                profile.getFullName(),
                code.getCode(),
                code.getQrToken(),
                profile.getAvatarUrl(),
                user.getStatus().name()
        );
    }

    private String normalizeRecoveryCode(String code) {
        return code.trim().toUpperCase().replaceAll("\\s+", "");
    }
}
