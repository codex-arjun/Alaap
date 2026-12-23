package com.alaap.modules.connection.repository;

import com.alaap.modules.connection.entity.UserConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserConnectionRepository extends JpaRepository<UserConnection, UUID> {
    Optional<UserConnection> findByUserAIdAndUserBId(UUID userAId, UUID userBId);

    @Query("""
        SELECT c FROM UserConnection c
        WHERE c.status = 'ACTIVE' AND (c.userA.id = :userId OR c.userB.id = :userId)
        ORDER BY c.createdAt DESC
    """)
    List<UserConnection> findActiveForUser(@Param("userId") UUID userId);

    @Query("""
        SELECT COUNT(c) FROM UserConnection c
        WHERE c.status = 'ACTIVE' AND (c.userA.id = :userId OR c.userB.id = :userId)
    """)
    long countActiveForUser(@Param("userId") UUID userId);

    long countByStatus(UserConnection.Status status);
    Page<UserConnection> findByStatusOrderByCreatedAtDesc(UserConnection.Status status, Pageable pageable);
}
