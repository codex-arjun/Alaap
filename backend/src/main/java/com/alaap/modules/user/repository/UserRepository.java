package com.alaap.modules.user.repository;

import com.alaap.modules.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);

    long countByStatusNot(User.UserStatus status);
    long countByStatus(User.UserStatus status);
    long countByCreatedAtAfter(Instant since);
    long countByLastActiveAtAfter(Instant since);

    @Query("""
        SELECT u FROM User u
        WHERE (:q IS NULL OR :q = ''
            OR LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%'))
            OR CAST(u.id AS string) = :q)
        ORDER BY u.createdAt DESC
    """)
    Page<User> searchAdmin(@Param("q") String query, Pageable pageable);
}
