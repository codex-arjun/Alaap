package com.alaap.modules.messaging.repository;

import com.alaap.modules.messaging.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {
    Optional<ChatMessage> findBySenderIdAndClientMessageId(UUID senderId, UUID clientMessageId);
    Page<ChatMessage> findByConversationIdOrderByCreatedAtDesc(UUID conversationId, Pageable pageable);
    Optional<ChatMessage> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);
    long countByCreatedAtAfter(Instant since);
    long countByCreatedAtBetween(Instant start, Instant end);
}
