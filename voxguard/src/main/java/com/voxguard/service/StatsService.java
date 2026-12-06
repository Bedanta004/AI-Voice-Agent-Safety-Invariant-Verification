package com.voxguard.service;

import com.voxguard.dto.RuleViolationCount;
import com.voxguard.dto.StatsResponse;
import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import com.voxguard.repository.CallRecordRepository;
import com.voxguard.repository.ViolationRecordRepository;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes aggregate safety and unique-call compliance metrics.
 */
@Service
public class StatsService {

    private final CallRecordRepository callRecordRepository;
    private final ViolationRecordRepository violationRecordRepository;
    private final RiskScoringService riskScoringService;

    public StatsService(
        CallRecordRepository callRecordRepository,
        ViolationRecordRepository violationRecordRepository,
        RiskScoringService riskScoringService
    ) {
        this.callRecordRepository = callRecordRepository;
        this.violationRecordRepository = violationRecordRepository;
        this.riskScoringService = riskScoringService;
    }

    @Transactional(readOnly = true)
    public StatsResponse getStats() {
        long totalUniqueCalls = callRecordRepository.count();
        long compliantCalls = callRecordRepository.countByStatus(CallStatus.COMPLIANT);
        long nonCompliantCalls = callRecordRepository.countByStatus(CallStatus.NON_COMPLIANT);
        long totalViolations = violationRecordRepository.count();

        double complianceRate = riskScoringService.calculateComplianceRate(compliantCalls, totalUniqueCalls);
        boolean hasData = totalUniqueCalls > 0;
        double averageRiskScore = hasData
            ? Math.round(callRecordRepository.findAverageRiskScore() * 100.0) / 100.0
            : 0.0;

        Map<Severity, Long> violationsBySeverity = initializeSeverityMap();
        for (Object[] row : violationRecordRepository.countBySeverity()) {
            Severity sev = (Severity) row[0];
            Long count = (Long) row[1];
            violationsBySeverity.put(sev, count);
        }

        Map<Severity, Long> callsByHighestSeverity = initializeSeverityMap();
        for (Object[] row : callRecordRepository.countCallsByHighestSeverity()) {
            Severity sev = (Severity) row[0];
            Long count = (Long) row[1];
            callsByHighestSeverity.put(sev, count);
        }

        List<RuleViolationCount> topRules = violationRecordRepository
            .findTopViolatedRules(PageRequest.of(0, 10))
            .stream()
            .map(row -> new RuleViolationCount(
                (String) row[0],
                (String) row[1],
                (Severity) row[2],
                (Long) row[3]
            ))
            .toList();

        return new StatsResponse(
            totalUniqueCalls,
            compliantCalls,
            nonCompliantCalls,
            totalViolations,
            complianceRate,
            hasData,
            averageRiskScore,
            violationsBySeverity,
            callsByHighestSeverity,
            topRules
        );
    }

    private static Map<Severity, Long> initializeSeverityMap() {
        Map<Severity, Long> map = new EnumMap<>(Severity.class);
        for (Severity severity : Severity.values()) {
            map.put(severity, 0L);
        }
        return map;
    }
}
