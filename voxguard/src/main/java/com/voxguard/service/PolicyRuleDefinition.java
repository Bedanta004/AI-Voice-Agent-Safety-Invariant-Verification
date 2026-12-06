package com.voxguard.service;

import com.voxguard.entity.Severity;
import java.util.List;

/**
 * JSON-deserialized configuration model for a single policy rule.
 */
public record PolicyRuleDefinition(
    String ruleId,
    String name,
    String description,
    String pattern,
    List<String> keywords,
    Severity severity,
    boolean enabled,
    String category,
    String remediation
) {
}
