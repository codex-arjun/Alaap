package com.alaap.modules.messaging.dto;

import com.alaap.modules.messaging.entity.ChatMessage.MessageType;
import com.alaap.modules.messaging.entity.Conversation.ConversationType;
import com.alaap.modules.messaging.entity.GroupMember.Role;
import com.alaap.modules.messaging.entity.MessageReceipt.Status;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class MessagingDtos {

    private MessagingDtos() {}

    public record CreateDirectConversationRequest(@NotNull UUID targetUserId) {}

    public record CreateGroupRequest(
            @NotBlank @Size(min = 2, max = 100) String name,
            @Size(max = 500) String description,
            @NotEmpty List<UUID> memberIds
    ) {}

    public record AttachmentInput(
            @NotBlank String objectKey,
            @NotBlank String mimeType,
            long fileSize,
            String fileNameEncrypted,
            @NotBlank @Size(min = 64, max = 64) String sha256Checksum,
            Integer durationMs,
            Integer width,
            Integer height
    ) {}

    public record SendMessageRequest(
            UUID clientMessageId,
            @NotNull UUID conversationId,
            @NotNull MessageType type,
            @NotBlank String ciphertext,
            @NotBlank String nonce,
            String algorithm,
            String senderKeyId,
            UUID replyToMessageId,
            boolean forwarded,
            List<AttachmentInput> attachments
    ) {}

    public record EditMessageRequest(
            @NotBlank String ciphertext,
            @NotBlank String nonce
    ) {}

    public record ReactionRequest(@NotBlank @Size(max = 16) String emoji) {}

    public record ReceiptRequest(
            @NotNull UUID messageId,
            @NotNull Status status
    ) {}

    public record TypingEvent(
            @NotNull UUID conversationId,
            boolean typing
    ) {}

    public record AttachmentDto(
            UUID id,
            String objectKey,
            String mimeType,
            long fileSize,
            String fileNameEncrypted,
            String sha256Checksum,
            Integer durationMs,
            Integer width,
            Integer height
    ) {}

    public record ReactionDto(
            UUID userId,
            String emoji,
            Instant createdAt
    ) {}

    public record ReceiptDto(
            UUID userId,
            Status status,
            Instant deliveredAt,
            Instant readAt
    ) {}

    public record MessageDto(
            UUID id,
            UUID clientMessageId,
            UUID conversationId,
            UUID senderId,
            String senderUsername,
            MessageType type,
            String ciphertext,
            String nonce,
            String algorithm,
            String senderKeyId,
            UUID replyToMessageId,
            boolean forwarded,
            boolean edited,
            boolean deletedForEveryone,
            Instant createdAt,
            Instant editedAt,
            List<AttachmentDto> attachments,
            List<ReactionDto> reactions,
            List<ReceiptDto> receipts
    ) {}

    public record GroupInfoDto(
            UUID groupId,
            String name,
            String description,
            String avatarUrl,
            int memberCount,
            Role myRole
    ) {}

    public record ConversationDto(
            UUID id,
            ConversationType type,
            PublicProfileDto peer,
            GroupInfoDto group,
            MessageDto lastMessage,
            int unreadCount,
            boolean muted,
            boolean pinned,
            Instant lastMessageAt,
            Instant createdAt
    ) {}

    public record GroupMemberDto(
            UUID userId,
            String username,
            String fullName,
            String avatarUrl,
            Role role,
            Instant joinedAt
    ) {}
}
