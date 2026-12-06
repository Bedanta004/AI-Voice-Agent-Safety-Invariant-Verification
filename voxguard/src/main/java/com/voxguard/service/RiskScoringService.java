package com.voxguard.service;

import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Single shared implementation of VoxGuard risk scoring and unique-call compliance calculation.
 */
@Service
public class RiskScoringService {

    public static final int MAX_RISK_SCORE = 100;

    public ScoringResult score(List<PolicyMatch> matches) {
        if (matches == null || matches.isEmpty()) {
            return new ScoringResult(CallStatus.COMPLIANT, 0, null, 0);
        }

        int totalWeight = 0;
        Severity highest = null;

        for (PolicyMatch match : matches) {
            Severity severity = match.severity();
            totalWeight += severity.getWeight();
            if (highest == null || severity.getWeight() > highest.getWeight()) {
                highest = severity;
            }
        }

        int cappedScore = Math.min(MAX_RISK_SCORE, totalWeight);
        return new ScoringResult(CallStatus.NON_COMPLIANT, cappedScore, highest, matches.size());
    }

    /**
     * Calculates compliance percentage over unique calls:
     * 100.0 * compliantUniqueCalls / totalUniqueCalls.
     * Returns 0.0 when totalUniqueCalls == 0 (documented no-data convention).
     */
    public double calculateComplianceRate(long compliantUniqueCalls, long totalUniqueCalls) {
        if (totalUniqueCalls <= 0) {
            return 0.0;
        }
        double raw = (100.0 * compliantUniqueCalls) / totalUniqueCalls;
        return Math.round(raw * 100.0) / 100.0;
    }

    public record ScoringResult(
        CallStatus status,
        int riskScore,
        Severity highestSeverity,
        int violationCount
    ) {
    }
}
