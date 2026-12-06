package com.voxguard.dto;

import java.util.List;

public record PoliciesResponse(
    int totalConfigured,
    int activeRules,
    int invalidRules,
    List<PolicyRuleResponse> rules
) {
}
