package com.alaap.modules.connection.repository;

import com.alaap.modules.connection.entity.BlockedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, UUID> {
    boolean existsByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);
    Optional<BlockedUser> findByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);
    List<BlockedUser> findByBlockerIdOrderByCreatedAtDesc(UUID blockerId);
    Page<BlockedUser> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
