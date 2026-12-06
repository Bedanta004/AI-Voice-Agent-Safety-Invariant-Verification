package com.voxguard.repository;

import com.voxguard.entity.CallRecord;
import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CallRecordRepository extends JpaRepository<CallRecord, Long> {

    Optional<CallRecord> findByCallId(String callId);

    @EntityGraph(attributePaths = "violations")
    Optional<CallRecord> findWithViolationsByCallId(String callId);

    @Query("SELECT c.callId FROM CallRecord c WHERE c.callId IN :callIds")
    List<String> findExistingCallIds(@Param("callIds") Collection<String> callIds);

    @Query("""
        SELECT c FROM CallRecord c
        WHERE (:status IS NULL OR c.status = :status)
          AND (:severity IS NULL OR c.highestSeverity = :severity)
          AND (
            :searchPattern IS NULL
            OR LOWER(c.callId) LIKE :searchPattern
            OR LOWER(c.customerId) LIKE :searchPattern
            OR LOWER(c.transcriptText) LIKE :searchPattern
          )
        """)
    Page<CallRecord> searchCalls(
        @Param("status") CallStatus status,
        @Param("severity") Severity severity,
        @Param("searchPattern") String searchPattern,
        Pageable pageable
    );

    long countByStatus(CallStatus status);

    @Query("SELECT COALESCE(AVG(c.riskScore), 0.0) FROM CallRecord c")
    double findAverageRiskScore();

    @Query("SELECT c.highestSeverity, COUNT(c) FROM CallRecord c WHERE c.highestSeverity IS NOT NULL GROUP BY c.highestSeverity")
    List<Object[]> countCallsByHighestSeverity();

    @Modifying
    @Query("DELETE FROM ViolationRecord v WHERE v.callRecord.id IN (SELECT c.id FROM CallRecord c WHERE c.callId LIKE :prefixPattern)")
    int deleteViolationsByCallIdPrefix(@Param("prefixPattern") String prefixPattern);

    @Modifying
    @Query("DELETE FROM CallRecord c WHERE c.callId LIKE :prefixPattern")
    int deleteCallsByCallIdPrefix(@Param("prefixPattern") String prefixPattern);
}
