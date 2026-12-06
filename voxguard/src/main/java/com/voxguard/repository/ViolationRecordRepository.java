package com.voxguard.repository;

import com.voxguard.entity.ViolationRecord;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ViolationRecordRepository extends JpaRepository<ViolationRecord, Long> {

    @Query("SELECT v.severity, COUNT(v) FROM ViolationRecord v GROUP BY v.severity")
    List<Object[]> countBySeverity();

    @Query("""
        SELECT v.ruleId, v.ruleName, v.severity, COUNT(v)
        FROM ViolationRecord v
        GROUP BY v.ruleId, v.ruleName, v.severity
        ORDER BY COUNT(v) DESC, v.ruleId ASC
        """)
    List<Object[]> findTopViolatedRules(Pageable pageable);
}
