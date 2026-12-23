package com.alaap.modules.messaging.repository;

import com.alaap.modules.messaging.entity.MessageReceipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageReceiptRepository extends JpaRepository<MessageReceipt, UUID> {
    Optional<MessageReceipt> findByMessageIdAndUserId(UUID messageId, UUID userId);
    List<MessageReceipt> findByMessageId(UUID messageId);
}
