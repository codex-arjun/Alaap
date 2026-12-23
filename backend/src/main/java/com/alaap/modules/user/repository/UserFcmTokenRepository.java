package com.alaap.modules.user.repository;

import com.alaap.modules.user.entity.UserFcmToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserFcmTokenRepository extends JpaRepository<UserFcmToken, UUID> {
    List<UserFcmToken> findByUserIdAndActiveTrue(UUID userId);
    Optional<UserFcmToken> findByToken(String token);
}
