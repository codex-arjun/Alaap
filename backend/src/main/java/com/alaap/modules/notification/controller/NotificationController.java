package com.alaap.modules.notification.controller;

import com.alaap.common.ApiResponse;
import com.alaap.common.PageResponse;
import com.alaap.modules.notification.service.NotificationService;
import com.alaap.modules.notification.service.NotificationService.NotificationDto;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notification center and unread counters")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationDto>>> list(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        var result = notificationService.list(principal.id(), PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of("count", notificationService.unreadCount(principal.id()))));
    }

    @PostMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(@AuthenticationPrincipal AlaapPrincipal principal,
                                                      @PathVariable UUID notificationId) {
        notificationService.markRead(principal.id(), notificationId);
        return ResponseEntity.ok(ApiResponse.okMessage("Marked as read"));
    }

    @PostMapping("/read-all")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllRead(
            @AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of("updated", notificationService.markAllRead(principal.id()))));
    }
}
