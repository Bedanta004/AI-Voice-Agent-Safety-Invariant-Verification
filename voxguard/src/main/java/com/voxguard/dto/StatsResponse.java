package com.voxguard.dto;

import com.voxguard.entity.Severity;
import java.util.List;
import java.util.Map;

public record StatsResponse(
    long totalUniqueCalls,
    long compliantCalls,
    long nonCompliantCalls,
    long totalViolations,
    double complianceRate,
    boolean hasData,
    double averageRiskScore,
    Map<Severity, Long> violationsBySeverity,
    Map<Severity, Long> callsByHighestSeverity,
    List<RuleViolationCount> topViolatedRules
) {
}
