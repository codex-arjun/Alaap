package com.alaap.modules.messaging.controller;

import com.alaap.common.ApiResponse;
import com.alaap.common.PageResponse;
import com.alaap.modules.messaging.dto.MessagingDtos.*;
import com.alaap.modules.messaging.service.MessagingService;
import com.alaap.security.AlaapPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
@Tag(name = "Messaging & Groups", description = "E2EE 1:1 & group conversations, receipts, reactions, pin/mute/delete")
public class MessagingController {

    private final MessagingService messagingService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ConversationDto>>> list(@AuthenticationPrincipal AlaapPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.listConversations(principal.id())));
    }

    @PostMapping("/direct")
    @Operation(summary = "Get or create a 1:1 conversation with an accepted connection")
    public ResponseEntity<ApiResponse<ConversationDto>> createDirect(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody CreateDirectConversationRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.getOrCreateDirectConversation(principal.id(), req.targetUserId())));
    }

    @PostMapping("/groups")
    @Operation(summary = "Create a group conversation")
    public ResponseEntity<ApiResponse<ConversationDto>> createGroup(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody CreateGroupRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(messagingService.createGroup(principal.id(), req)));
    }

    @GetMapping("/{conversationId}/members")
    public ResponseEntity<ApiResponse<List<GroupMemberDto>>> groupMembers(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID conversationId) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.listGroupMembers(principal.id(), conversationId)));
    }

    @GetMapping("/{conversationId}/messages")
    public ResponseEntity<ApiResponse<PageResponse<MessageDto>>> getMessages(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "40") int size) {
        var result = messagingService.getMessages(principal.id(), conversationId, PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(result)));
    }

    @PostMapping("/messages")
    @Operation(summary = "Send an end-to-end encrypted message (idempotent via clientMessageId)")
    public ResponseEntity<ApiResponse<MessageDto>> sendMessage(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody SendMessageRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(messagingService.sendMessage(principal.id(), req)));
    }

    @PatchMapping("/messages/{messageId}")
    public ResponseEntity<ApiResponse<MessageDto>> editMessage(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID messageId,
            @Valid @RequestBody EditMessageRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.editMessage(principal.id(), messageId, req)));
    }

    @DeleteMapping("/messages/{messageId}")
    public ResponseEntity<ApiResponse<MessageDto>> deleteMessage(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID messageId) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.deleteMessage(principal.id(), messageId)));
    }

    @PostMapping("/messages/{messageId}/reactions")
    public ResponseEntity<ApiResponse<List<ReactionDto>>> toggleReaction(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @PathVariable UUID messageId,
            @Valid @RequestBody ReactionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.toggleReaction(principal.id(), messageId, req.emoji())));
    }

    @PostMapping("/messages/receipts")
    public ResponseEntity<ApiResponse<ReceiptDto>> updateReceipt(
            @AuthenticationPrincipal AlaapPrincipal principal,
            @Valid @RequestBody ReceiptRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(messagingService.updateReceipt(principal.id(), req)));
    }

    @PatchMapping("/{conversationId}/mute")
    public ResponseEntity<ApiResponse<Void>> mute(@AuthenticationPrincipal AlaapPrincipal principal,
                                                  @PathVariable UUID conversationId,
                                                  @RequestBody Map<String, Boolean> body) {
        messagingService.setMuted(principal.id(), conversationId, Boolean.TRUE.equals(body.get("muted")));
        return ResponseEntity.ok(ApiResponse.okMessage("Mute setting updated"));
    }

    @PatchMapping("/{conversationId}/pin")
    public ResponseEntity<ApiResponse<Void>> pin(@AuthenticationPrincipal AlaapPrincipal principal,
                                                 @PathVariable UUID conversationId,
                                                 @RequestBody Map<String, Boolean> body) {
        messagingService.setPinned(principal.id(), conversationId, Boolean.TRUE.equals(body.get("pinned")));
        return ResponseEntity.ok(ApiResponse.okMessage("Pin setting updated"));
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<Void>> deleteConversation(@AuthenticationPrincipal AlaapPrincipal principal,
                                                                @PathVariable UUID conversationId) {
        messagingService.deleteConversationForMe(principal.id(), conversationId);
        return ResponseEntity.ok(ApiResponse.okMessage("Conversation deleted"));
    }
}
