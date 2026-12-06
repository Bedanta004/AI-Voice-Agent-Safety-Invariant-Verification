package com.voxguard.dto;

import com.voxguard.entity.Severity;

public record RuleViolationCount(
    String ruleId,
    String ruleName,
    Severity severity,
    long count
) {
}
