package com.alaap.modules.messaging.service;

import com.alaap.common.ApiException;
import com.alaap.modules.connection.service.ConnectionService;
import com.alaap.modules.messaging.dto.MessagingDtos.*;
import com.alaap.modules.messaging.entity.*;
import com.alaap.modules.messaging.entity.Conversation.ConversationType;
import com.alaap.modules.messaging.entity.GroupMember.Role;
import com.alaap.modules.messaging.entity.MessageReceipt.Status;
import com.alaap.modules.messaging.repository.*;
import com.alaap.modules.notification.service.NotificationService;
import com.alaap.modules.user.dto.UserDtos.PublicProfileDto;
import com.alaap.modules.user.entity.User;
import com.alaap.modules.user.repository.UserProfileRepository;
import com.alaap.modules.user.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MessagingService {

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final ChatGroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChatMessageRepository messageRepository;
    private final MessageAttachmentRepository attachmentRepository;
    private final MessageReceiptRepository receiptRepository;
    private final MessageReactionRepository reactionRepository;
    private final ConnectionService connectionService;
    private final UserProfileService profileService;
    private final UserProfileRepository profileRepository;
    private final NotificationService notificationService;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public ConversationDto getOrCreateDirectConversation(UUID userId, UUID targetUserId) {
        if (userId.equals(targetUserId)) {
            throw ApiException.badRequest("SELF_CHAT", "Cannot create a direct conversation with yourself");
        }
        if (connectionService.isBlockedEitherWay(userId, targetUserId)) {
            throw ApiException.forbidden("USER_BLOCKED", "Cannot message a blocked user");
        }
        if (!connectionService.areConnected(userId, targetUserId)) {
            throw ApiException.forbidden("NOT_CONNECTED", "Only accepted connections can communicate");
        }

        UUID[] pair = ConnectionService.canonicalPair(userId, targetUserId);
        String directKey = pair[0] + ":" + pair[1];

        Conversation conv = conversationRepository.findByDirectKey(directKey).orElseGet(() -> {
            Conversation c = conversationRepository.save(Conversation.builder()
                    .type(ConversationType.DIRECT)
                    .directKey(directKey)
                    .build());
            User u1 = profileService.getActiveUser(userId);
            User u2 = profileService.getActiveUser(targetUserId);
            participantRepository.save(ConversationParticipant.builder().conversation(c).user(u1).build());
            participantRepository.save(ConversationParticipant.builder().conversation(c).user(u2).build());
            return c;
        });

        ConversationParticipant myParticipant = participantRepository
                .findByConversationIdAndUserId(conv.getId(), userId).orElseThrow();
        if (myParticipant.getDeletedAt() != null) {
            myParticipant.setDeletedAt(null);
            participantRepository.save(myParticipant);
        }
        return toConversationDto(myParticipant, userId);
    }

    @Transactional
    public ConversationDto createGroup(UUID creatorId, CreateGroupRequest req) {
        User creator = profileService.getActiveUser(creatorId);
        Set<UUID> memberIds = new LinkedHashSet<>(req.memberIds());
        memberIds.remove(creatorId);

        for (UUID mId : memberIds) {
            if (!connectionService.areConnected(creatorId, mId)) {
                throw ApiException.forbidden("NOT_CONNECTED", "All invited members must be accepted connections");
            }
        }

        Conversation conv = conversationRepository.save(Conversation.builder()
                .type(ConversationType.GROUP)
                .lastMessageAt(Instant.now())
                .build());

        ChatGroup group = groupRepository.save(ChatGroup.builder()
                .conversation(conv)
                .name(req.name().trim())
                .description(req.description() != null ? req.description().trim() : null)
                .createdBy(creator)
                .build());

        ConversationParticipant ownerPart = participantRepository.save(
                ConversationParticipant.builder().conversation(conv).user(creator).build());
        groupMemberRepository.save(GroupMember.builder().group(group).user(creator).role(Role.OWNER).build());

        for (UUID memberId : memberIds) {
            User member = profileService.getActiveUser(memberId);
            participantRepository.save(ConversationParticipant.builder().conversation(conv).user(member).build());
            groupMemberRepository.save(GroupMember.builder().group(group).user(member).role(Role.MEMBER).build());
            notificationService.notifyUser(
                    memberId,
                    "GROUP_INVITE",
                    "Added to group",
                    "@" + creator.getUsername() + " added you to \"" + group.getName() + "\"",
                    Map.of("conversationId", conv.getId().toString(), "groupId", group.getId().toString())
            );
        }

        return toConversationDto(ownerPart, creatorId);
    }

    @Transactional(readOnly = true)
    public List<ConversationDto> listConversations(UUID userId) {
        return participantRepository.findActiveConversationsForUser(userId).stream()
                .map(cp -> toConversationDto(cp, userId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GroupMemberDto> listGroupMembers(UUID userId, UUID conversationId) {
        requireParticipant(conversationId, userId);
        ChatGroup group = groupRepository.findByConversationId(conversationId)
                .orElseThrow(() -> ApiException.notFound("GROUP_NOT_FOUND", "Not a group conversation"));
        return groupMemberRepository.findByGroupId(group.getId()).stream()
                .map(gm -> {
                    var profile = profileRepository.findByUserId(gm.getUser().getId()).orElse(null);
                    return new GroupMemberDto(
                            gm.getUser().getId(),
                            gm.getUser().getUsername(),
                            profile != null ? profile.getFullName() : gm.getUser().getUsername(),
                            profile != null ? profile.getAvatarUrl() : null,
                            gm.getRole(),
                            gm.getJoinedAt()
                    );
                })
                .toList();
    }

    @Transactional
    public MessageDto sendMessage(UUID senderId, SendMessageRequest req) {
        ConversationParticipant senderPart = requireParticipant(req.conversationId(), senderId);
        Conversation conv = senderPart.getConversation();

        // Deduplicate retried client messages
        if (req.clientMessageId() != null) {
            Optional<ChatMessage> existing = messageRepository.findBySenderIdAndClientMessageId(senderId, req.clientMessageId());
            if (existing.isPresent()) {
                return toMessageDto(existing.get());
            }
        }

        List<ConversationParticipant> participants = participantRepository.findByConversationId(conv.getId());
        if (conv.getType() == ConversationType.DIRECT) {
            for (ConversationParticipant p : participants) {
                if (!p.getUser().getId().equals(senderId) && connectionService.isBlockedEitherWay(senderId, p.getUser().getId())) {
                    throw ApiException.forbidden("USER_BLOCKED", "Cannot send message to a blocked user");
                }
            }
        }

        User sender = profileService.getActiveUser(senderId);
        ChatMessage saved = messageRepository.save(ChatMessage.builder()
                .clientMessageId(req.clientMessageId())
                .conversation(conv)
                .sender(sender)
                .type(req.type())
                .ciphertext(req.ciphertext())
                .nonce(req.nonce())
                .algorithm(req.algorithm() != null && !req.algorithm().isBlank() ? req.algorithm() : "AES-256-GCM")
                .senderKeyId(req.senderKeyId())
                .replyToMessageId(req.replyToMessageId())
                .forwarded(req.forwarded())
                .build());

        if (req.attachments() != null) {
            for (AttachmentInput a : req.attachments()) {
                attachmentRepository.save(MessageAttachment.builder()
                        .message(saved)
                        .objectKey(a.objectKey())
                        .mimeType(a.mimeType())
                        .fileSize(a.fileSize())
                        .fileNameEncrypted(a.fileNameEncrypted())
                        .sha256Checksum(a.sha256Checksum())
                        .durationMs(a.durationMs())
                        .width(a.width())
                        .height(a.height())
                        .build());
            }
        }

        conv.setLastMessageAt(saved.getCreatedAt());
        conversationRepository.save(conv);

        MessageDto dto = toMessageDto(saved);
        for (ConversationParticipant p : participants) {
            UUID uid = p.getUser().getId();
            if (!uid.equals(senderId)) {
                receiptRepository.save(MessageReceipt.builder()
                        .message(saved)
                        .user(p.getUser())
                        .status(Status.SENT)
                        .build());
                p.setUnreadCount(p.getUnreadCount() + 1);
                p.setDeletedAt(null);
                participantRepository.save(p);

                if (!p.isMuted()) {
                    notificationService.notifyUser(
                            uid,
                            "NEW_MESSAGE",
                            "New message from @" + sender.getUsername(),
                            "Sent an encrypted " + req.type().name().toLowerCase() + " message",
                            Map.of("conversationId", conv.getId().toString(), "messageId", saved.getId().toString())
                    );
                }
            }
            messagingTemplate.convertAndSendToUser(uid.toString(), "/queue/messages", dto);
        }

        return dto;
    }

    @Transactional(readOnly = true)
    public Page<MessageDto> getMessages(UUID userId, UUID conversationId, Pageable pageable) {
        requireParticipant(conversationId, userId);
        return messageRepository.findByConversationIdOrderByCreatedAtDesc(conversationId, pageable)
                .map(this::toMessageDto);
    }

    @Transactional
    public MessageDto editMessage(UUID userId, UUID messageId, EditMessageRequest req) {
        ChatMessage msg = messageRepository.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "Message not found"));
        if (!msg.getSender().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Only the sender can edit a message");
        }
        if (msg.isDeletedForEveryone()) {
            throw ApiException.badRequest("MESSAGE_DELETED", "Cannot edit a deleted message");
        }
        msg.setCiphertext(req.ciphertext());
        msg.setNonce(req.nonce());
        msg.setEdited(true);
        msg.setEditedAt(Instant.now());
        messageRepository.save(msg);

        MessageDto dto = toMessageDto(msg);
        broadcastToConversation(msg.getConversation().getId(), "/queue/messages", dto);
        return dto;
    }

    @Transactional
    public MessageDto deleteMessage(UUID userId, UUID messageId) {
        ChatMessage msg = messageRepository.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "Message not found"));
        if (!msg.getSender().getId().equals(userId)) {
            throw ApiException.forbidden("FORBIDDEN", "Only the sender can delete a message for everyone");
        }
        msg.setDeletedForEveryone(true);
        msg.setDeletedAt(Instant.now());
        msg.setCiphertext("");
        msg.setNonce("deleted");
        messageRepository.save(msg);

        MessageDto dto = toMessageDto(msg);
        broadcastToConversation(msg.getConversation().getId(), "/queue/messages", dto);
        return dto;
    }

    @Transactional
    public List<ReactionDto> toggleReaction(UUID userId, UUID messageId, String emoji) {
        ChatMessage msg = messageRepository.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "Message not found"));
        requireParticipant(msg.getConversation().getId(), userId);

        Optional<MessageReaction> existing = reactionRepository
                .findByMessageIdAndUserIdAndEmoji(messageId, userId, emoji.trim());
        if (existing.isPresent()) {
            reactionRepository.delete(existing.get());
        } else {
            User user = profileService.getActiveUser(userId);
            reactionRepository.save(MessageReaction.builder()
                    .message(msg)
                    .user(user)
                    .emoji(emoji.trim())
                    .build());
        }

        List<ReactionDto> reactions = reactionRepository.findByMessageId(messageId).stream()
                .map(r -> new ReactionDto(r.getUser().getId(), r.getEmoji(), r.getCreatedAt()))
                .toList();

        broadcastToConversation(msg.getConversation().getId(), "/queue/reactions", Map.of(
                "messageId", messageId.toString(),
                "conversationId", msg.getConversation().getId().toString(),
                "reactions", reactions
        ));
        return reactions;
    }

    @Transactional
    public ReceiptDto updateReceipt(UUID userId, ReceiptRequest req) {
        ChatMessage msg = messageRepository.findById(req.messageId())
                .orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "Message not found"));
        ConversationParticipant participant = requireParticipant(msg.getConversation().getId(), userId);

        MessageReceipt receipt = receiptRepository.findByMessageIdAndUserId(msg.getId(), userId)
                .orElseGet(() -> MessageReceipt.builder()
                        .message(msg)
                        .user(participant.getUser())
                        .status(Status.SENT)
                        .build());

        Instant now = Instant.now();
        if (req.status() == Status.DELIVERED && receipt.getStatus() == Status.SENT) {
            receipt.setStatus(Status.DELIVERED);
            receipt.setDeliveredAt(now);
        } else if (req.status() == Status.READ) {
            if (receipt.getDeliveredAt() == null) receipt.setDeliveredAt(now);
            receipt.setStatus(Status.READ);
            receipt.setReadAt(now);
            participant.setLastReadAt(now);
            participant.setUnreadCount(0);
            participantRepository.save(participant);
        }
        receiptRepository.save(receipt);

        ReceiptDto dto = new ReceiptDto(userId, receipt.getStatus(), receipt.getDeliveredAt(), receipt.getReadAt());
        messagingTemplate.convertAndSendToUser(msg.getSender().getId().toString(), "/queue/receipts", Map.of(
                "messageId", msg.getId().toString(),
                "conversationId", msg.getConversation().getId().toString(),
                "receipt", dto
        ));
        return dto;
    }

    @Transactional
    public void sendTypingIndicator(UUID userId, TypingEvent event) {
        requireParticipant(event.conversationId(), userId);
        Map<String, Object> payload = Map.of(
                "conversationId", event.conversationId().toString(),
                "userId", userId.toString(),
                "typing", event.typing(),
                "timestamp", Instant.now().toString()
        );
        for (ConversationParticipant p : participantRepository.findByConversationId(event.conversationId())) {
            if (!p.getUser().getId().equals(userId)) {
                messagingTemplate.convertAndSendToUser(p.getUser().getId().toString(), "/queue/typing", payload);
            }
        }
    }

    @Transactional
    public void setMuted(UUID userId, UUID conversationId, boolean muted) {
        ConversationParticipant cp = requireParticipant(conversationId, userId);
        cp.setMuted(muted);
        participantRepository.save(cp);
    }

    @Transactional
    public void setPinned(UUID userId, UUID conversationId, boolean pinned) {
        ConversationParticipant cp = requireParticipant(conversationId, userId);
        cp.setPinned(pinned);
        participantRepository.save(cp);
    }

    @Transactional
    public void deleteConversationForMe(UUID userId, UUID conversationId) {
        ConversationParticipant cp = requireParticipant(conversationId, userId);
        cp.setDeletedAt(Instant.now());
        cp.setUnreadCount(0);
        participantRepository.save(cp);
    }

    private ConversationParticipant requireParticipant(UUID conversationId, UUID userId) {
        return participantRepository.findByConversationIdAndUserId(conversationId, userId)
                .orElseThrow(() -> ApiException.forbidden("NOT_PARTICIPANT", "You are not a member of this conversation"));
    }

    private void broadcastToConversation(UUID conversationId, String destination, Object payload) {
        for (ConversationParticipant p : participantRepository.findByConversationId(conversationId)) {
            messagingTemplate.convertAndSendToUser(p.getUser().getId().toString(), destination, payload);
        }
    }

    private ConversationDto toConversationDto(ConversationParticipant cp, UUID viewerId) {
        Conversation conv = cp.getConversation();
        PublicProfileDto peer = null;
        GroupInfoDto groupInfo = null;

        if (conv.getType() == ConversationType.DIRECT) {
            User other = participantRepository.findByConversationId(conv.getId()).stream()
                    .map(ConversationParticipant::getUser)
                    .filter(u -> !u.getId().equals(viewerId))
                    .findFirst()
                    .orElse(null);
            if (other != null) {
                boolean connected = connectionService.areConnected(viewerId, other.getId());
                peer = profileService.buildPublicProfile(other, viewerId, connected, connected ? "CONNECTED" : "NONE");
            }
        } else {
            ChatGroup g = groupRepository.findByConversationId(conv.getId()).orElse(null);
            if (g != null) {
                Role myRole = groupMemberRepository.findByGroupIdAndUserId(g.getId(), viewerId)
                        .map(GroupMember::getRole).orElse(Role.MEMBER);
                groupInfo = new GroupInfoDto(
                        g.getId(), g.getName(), g.getDescription(), null,
                        (int) groupMemberRepository.countByGroupId(g.getId()), myRole
                );
            }
        }

        MessageDto lastMsg = messageRepository.findFirstByConversationIdOrderByCreatedAtDesc(conv.getId())
                .map(this::toMessageDto).orElse(null);

        return new ConversationDto(
                conv.getId(), conv.getType(), peer, groupInfo, lastMsg,
                cp.getUnreadCount(), cp.isMuted(), cp.isPinned(),
                conv.getLastMessageAt(), conv.getCreatedAt()
        );
    }

    private MessageDto toMessageDto(ChatMessage m) {
        List<AttachmentDto> attachments = attachmentRepository.findByMessageId(m.getId()).stream()
                .map(a -> new AttachmentDto(a.getId(), a.getObjectKey(), a.getMimeType(), a.getFileSize(),
                        a.getFileNameEncrypted(), a.getSha256Checksum(), a.getDurationMs(), a.getWidth(), a.getHeight()))
                .toList();
        List<ReactionDto> reactions = reactionRepository.findByMessageId(m.getId()).stream()
                .map(r -> new ReactionDto(r.getUser().getId(), r.getEmoji(), r.getCreatedAt()))
                .toList();
        List<ReceiptDto> receipts = receiptRepository.findByMessageId(m.getId()).stream()
                .map(r -> new ReceiptDto(r.getUser().getId(), r.getStatus(), r.getDeliveredAt(), r.getReadAt()))
                .toList();

        return new MessageDto(
                m.getId(), m.getClientMessageId(), m.getConversation().getId(),
                m.getSender().getId(), m.getSender().getUsername(),
                m.getType(), m.getCiphertext(), m.getNonce(), m.getAlgorithm(), m.getSenderKeyId(),
                m.getReplyToMessageId(), m.isForwarded(), m.isEdited(), m.isDeletedForEveryone(),
                m.getCreatedAt(), m.getEditedAt(), attachments, reactions, receipts
        );
    }
}
