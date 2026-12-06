package com.voxguard.dto;

import com.voxguard.entity.Severity;
import java.util.List;

public record PolicyRuleResponse(
    String ruleId,
    String name,
    String description,
    String pattern,
    List<String> keywords,
    Severity severity,
    boolean enabled,
    boolean valid,
    String validationError,
    String category,
    String remediation
) {
}
