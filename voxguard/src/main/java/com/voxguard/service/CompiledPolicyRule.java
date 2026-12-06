package com.voxguard.service;

import java.util.regex.Pattern;

/**
 * Immutable compiled representation of a policy rule.
 * Pattern instances are thread-safe; Matchers must be created per evaluation call.
 */
public record CompiledPolicyRule(
    PolicyRuleDefinition definition,
    Pattern compiledPattern,
    boolean valid,
    String validationError
) {
    public boolean isActive() {
        return definition.enabled() && valid && compiledPattern != null;
    }
}
