package com.alaap.modules.calling.repository;

import com.alaap.modules.calling.entity.CallParticipant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CallParticipantRepository extends JpaRepository<CallParticipant, UUID> {
    List<CallParticipant> findByCallId(UUID callId);
    Optional<CallParticipant> findByCallIdAndUserId(UUID callId, UUID userId);

    @Query("""
        SELECT cp FROM CallParticipant cp
        JOIN FETCH cp.call c
        WHERE cp.user.id = :userId
        ORDER BY c.startedAt DESC
    """)
    Page<CallParticipant> findHistoryForUser(@Param("userId") UUID userId, Pageable pageable);
}
