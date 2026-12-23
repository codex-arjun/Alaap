package com.alaap.modules.messaging.repository;

import com.alaap.modules.messaging.entity.ChatGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChatGroupRepository extends JpaRepository<ChatGroup, UUID> {
    Optional<ChatGroup> findByConversationId(UUID conversationId);
}
