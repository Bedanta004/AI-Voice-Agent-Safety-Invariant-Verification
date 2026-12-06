package com.voxguard.dto;

import com.voxguard.entity.Severity;
import java.time.LocalDateTime;

public record ViolationResponse(
    Long id,
    String ruleId,
    String ruleName,
    String description,
    Severity severity,
    String category,
    String remediation,
    String evidenceSnippet,
    int matchStart,
    int matchEnd,
    int riskContribution,
    LocalDateTime detectedAt
) {
}
