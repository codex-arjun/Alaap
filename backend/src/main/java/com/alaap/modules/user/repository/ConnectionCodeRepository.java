package com.alaap.modules.user.repository;

import com.alaap.modules.user.entity.ConnectionCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConnectionCodeRepository extends JpaRepository<ConnectionCode, UUID> {
    Optional<ConnectionCode> findByUserIdAndActiveTrue(UUID userId);
    Optional<ConnectionCode> findByCodeIgnoreCaseAndActiveTrue(String code);
    Optional<ConnectionCode> findByQrTokenAndActiveTrue(String qrToken);
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByQrToken(String qrToken);
}
