package com.voxguard.service;

import com.voxguard.entity.Severity;

/**
 * Immutable violation match produced by the policy engine for a single transcript.
 */
public record PolicyMatch(
    String ruleId,
    String ruleName,
    String description,
    Severity severity,
    String category,
    String remediation,
    String evidenceSnippet,
    int matchStart,
    int matchEnd,
    int riskContribution
) {
}
