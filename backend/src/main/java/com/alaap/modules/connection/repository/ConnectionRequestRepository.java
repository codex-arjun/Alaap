package com.alaap.modules.connection.repository;

import com.alaap.modules.connection.entity.ConnectionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConnectionRequestRepository extends JpaRepository<ConnectionRequest, UUID> {
    List<ConnectionRequest> findByReceiverIdAndStatusOrderByCreatedAtDesc(UUID receiverId, ConnectionRequest.Status status);
    List<ConnectionRequest> findBySenderIdAndStatusOrderByCreatedAtDesc(UUID senderId, ConnectionRequest.Status status);
    long countByStatus(ConnectionRequest.Status status);
    Page<ConnectionRequest> findByStatusOrderByCreatedAtDesc(ConnectionRequest.Status status, Pageable pageable);

    @Query("""
        SELECT r FROM ConnectionRequest r
        WHERE r.status = 'PENDING'
          AND ((r.sender.id = :u1 AND r.receiver.id = :u2) OR (r.sender.id = :u2 AND r.receiver.id = :u1))
    """)
    Optional<ConnectionRequest> findPendingBetween(@Param("u1") UUID u1, @Param("u2") UUID u2);
}
