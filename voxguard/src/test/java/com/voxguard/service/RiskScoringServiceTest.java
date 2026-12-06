package com.voxguard.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiskScoringServiceTest {

    private final RiskScoringService scoringService = new RiskScoringService();

    @Test
    void zeroViolationsProducesCompliantZeroScore() {
        RiskScoringService.ScoringResult result = scoringService.score(List.of());

        assertThat(result.status()).isEqualTo(CallStatus.COMPLIANT);
        assertThat(result.riskScore()).isZero();
        assertThat(result.highestSeverity()).isNull();
        assertThat(result.violationCount()).isZero();
    }

    @Test
    void singleAndMultipleViolationsSumSeverityWeightsAndComputeHighestSeverity() {
        List<PolicyMatch> matches = List.of(
            match("RULE-009", Severity.LOW),
            match("RULE-006", Severity.MEDIUM),
            match("RULE-001", Severity.HIGH),
            match("RULE-008", Severity.CRITICAL)
        );

        RiskScoringService.ScoringResult result = scoringService.score(matches);

        assertThat(result.status()).isEqualTo(CallStatus.NON_COMPLIANT);
        assertThat(result.riskScore()).isEqualTo(1 + 2 + 3 + 4);
        assertThat(result.highestSeverity()).isEqualTo(Severity.CRITICAL);
        assertThat(result.violationCount()).isEqualTo(4);
    }

    @Test
    void riskScoreIsCappedAtMaximum() {
        List<PolicyMatch> manyCritical = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            manyCritical.add(match("RULE-008", Severity.CRITICAL));
        }

        RiskScoringService.ScoringResult result = scoringService.score(manyCritical);
        assertThat(result.riskScore()).isEqualTo(RiskScoringService.MAX_RISK_SCORE);
    }

    @Test
    void complianceRateUsesUniqueCallsAndDocumentsZeroCallsBehavior() {
        assertThat(scoringService.calculateComplianceRate(0, 0)).isEqualTo(0.0);
        assertThat(scoringService.calculateComplianceRate(10, 10)).isEqualTo(100.0);
        assertThat(scoringService.calculateComplianceRate(3, 4)).isEqualTo(75.0);
        assertThat(scoringService.calculateComplianceRate(1, 3)).isEqualTo(33.33);
    }

    private static PolicyMatch match(String ruleId, Severity severity) {
        return new PolicyMatch(
            ruleId,
            "Name",
            "Desc",
            severity,
            "Cat",
            "Rem",
            "snippet",
            0,
            7,
            severity.getWeight()
        );
    }
}
