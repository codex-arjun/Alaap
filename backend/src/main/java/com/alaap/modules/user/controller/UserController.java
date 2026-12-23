package com.alaap.modules.user.controller;

import com.alaap.common.ApiResponse;
import com.alaap.modules.user.dto.UserDtos.*;
import com.alaap.modules.user.service.UserProfileService;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users & Profile", description = "Profile, privacy settings, QR identity, E2EE public keys, and FCM tokens")
public class UserController {

    private final UserProfileService profileService;

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user's profile and connection identity")
    public ResponseEntity<ApiResponse<MyProfileDto>> getMe(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getMyProfile(principal.id())));
    }

    @PatchMapping("/me")
    @Operation(summary = "Update current user's profile")
    public ResponseEntity<ApiResponse<MyProfileDto>> updateMe(@AuthenticationPrincipal AlaapPrincipal principal,
                                                              @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.updateProfile(principal.id(), request)));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Soft-delete and anonymize current user account")
    public ResponseEntity<ApiResponse<Void>> deleteMe(@AuthenticationPrincipal AlaapPrincipal principal) {
        profileService.deleteMyAccount(principal.id());
        return ResponseEntity.ok(ApiResponse.okMessage("Account deleted successfully"));
    }

    @GetMapping("/me/privacy")
    @Operation(summary = "Get current user's privacy settings")
    public ResponseEntity<ApiResponse<PrivacySettingsDto>> getPrivacy(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getPrivacy(principal.id())));
    }

    @PutMapping("/me/privacy")
    @Operation(summary = "Update privacy settings (age/gender/online status/calls/requests)")
    public ResponseEntity<ApiResponse<PrivacySettingsDto>> updatePrivacy(@AuthenticationPrincipal AlaapPrincipal principal,
                                                                         @Valid @RequestBody PrivacySettingsDto request) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.updatePrivacy(principal.id(), request)));
    }

    @GetMapping("/me/connection-code")
    @Operation(summary = "Get personal connection code and opaque QR payload")
    public ResponseEntity<ApiResponse<ConnectionCodeDto>> getConnectionCode(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getMyConnectionCode(principal.id())));
    }

    @PostMapping("/me/connection-code/rotate")
    @Operation(summary = "Rotate connection code and QR token (invalidates previous ones)")
    public ResponseEntity<ApiResponse<ConnectionCodeDto>> rotateConnectionCode(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.rotateConnectionCode(principal.id())));
    }

    @GetMapping(value = "/me/qr-code.png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Render personal QR code as PNG image")
    public ResponseEntity<byte[]> getQrCodePng(@AuthenticationPrincipal AlaapPrincipal principal,
                                               @RequestParam(defaultValue = "320") int size) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(profileService.generateMyQrCodePng(principal.id(), size));
    }

    @PostMapping("/me/keys")
    @Operation(summary = "Register or update client E2EE public identity key")
    public ResponseEntity<ApiResponse<DeviceKeyDto>> registerKey(@AuthenticationPrincipal AlaapPrincipal principal,
                                                                 @Valid @RequestBody RegisterDeviceKeyRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.registerDeviceKey(principal.id(), request)));
    }

    @GetMapping("/{userId}/keys")
    @Operation(summary = "Fetch a user's active public E2EE keys for session establishment")
    public ResponseEntity<ApiResponse<List<DeviceKeyDto>>> getUserKeys(@PathVariable UUID userId) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getUserDeviceKeys(userId)));
    }

    @PostMapping("/me/fcm-token")
    @Operation(summary = "Register Firebase Cloud Messaging token for background push notifications")
    public ResponseEntity<ApiResponse<Void>> registerFcmToken(@AuthenticationPrincipal AlaapPrincipal principal,
                                                              @Valid @RequestBody RegisterFcmTokenRequest request) {
        profileService.registerFcmToken(principal.id(), request);
        return ResponseEntity.ok(ApiResponse.okMessage("Push token registered"));
    }
}
