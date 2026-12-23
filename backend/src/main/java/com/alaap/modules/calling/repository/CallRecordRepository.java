package com.alaap.modules.calling.repository;

import com.alaap.modules.calling.entity.CallRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CallRecordRepository extends JpaRepository<CallRecord, UUID> {
    long countByStatusIn(java.util.Collection<CallRecord.Status> statuses);
    long countByCallType(CallRecord.CallType callType);
}
