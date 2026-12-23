package com.alaap.modules.messaging.repository;

import com.alaap.modules.messaging.entity.ConversationParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationParticipantRepository extends JpaRepository<ConversationParticipant, UUID> {
    Optional<ConversationParticipant> findByConversationIdAndUserId(UUID conversationId, UUID userId);
    List<ConversationParticipant> findByConversationId(UUID conversationId);
    boolean existsByConversationIdAndUserId(UUID conversationId, UUID userId);

    @Query("""
        SELECT cp FROM ConversationParticipant cp
        JOIN FETCH cp.conversation c
        WHERE cp.user.id = :userId AND cp.deletedAt IS NULL
        ORDER BY cp.pinned DESC, c.lastMessageAt DESC NULLS LAST, c.createdAt DESC
    """)
    List<ConversationParticipant> findActiveConversationsForUser(@Param("userId") UUID userId);
}
