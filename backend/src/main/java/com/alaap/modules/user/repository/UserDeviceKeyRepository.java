package com.alaap.modules.user.repository;

import com.alaap.modules.user.entity.UserDeviceKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDeviceKeyRepository extends JpaRepository<UserDeviceKey, UUID> {
    List<UserDeviceKey> findByUserIdAndActiveTrue(UUID userId);
    Optional<UserDeviceKey> findByUserIdAndKeyId(UUID userId, String keyId);
}
