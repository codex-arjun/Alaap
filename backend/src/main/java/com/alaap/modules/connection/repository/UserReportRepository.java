package com.alaap.modules.connection.repository;

import com.alaap.modules.connection.entity.UserReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserReportRepository extends JpaRepository<UserReport, UUID> {
    long countByStatus(UserReport.Status status);
    Page<UserReport> findByStatusOrderByCreatedAtDesc(UserReport.Status status, Pageable pageable);
    Page<UserReport> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
