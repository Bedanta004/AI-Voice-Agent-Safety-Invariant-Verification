package com.voxguard.util;

import com.voxguard.exception.InvalidPolicyException;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Validates and compiles policy regexes while rejecting potentially catastrophic constructs.
 */
public final class RegexSafetyValidator {

    public static final int MAX_PATTERN_LENGTH = 500;

    // Heuristic guard against ReDoS nested quantifiers like (a+)+, (.*)*, ([^x]+){2,}
    // Optional groups (...)? are excluded since they match at most once and do not cause exponential backtracking.
    private static final Pattern NESTED_QUANTIFIER_PATTERN = Pattern.compile(
        "\\((?:[^()\\\\]|\\\\.)*[+*](?:[^()\\\\]|\\\\.)*\\)[+*{]"
    );

    private RegexSafetyValidator() {
    }

    public static Pattern compileSafely(String regex) {
        if (regex == null || regex.isBlank()) {
            throw new InvalidPolicyException("Policy regex pattern must not be blank");
        }
        if (regex.length() > MAX_PATTERN_LENGTH) {
            throw new InvalidPolicyException(
                "Policy regex exceeds maximum length of " + MAX_PATTERN_LENGTH + " characters"
            );
        }
        if (NESTED_QUANTIFIER_PATTERN.matcher(regex).find()) {
            throw new InvalidPolicyException(
                "Policy regex contains potentially catastrophic nested quantifiers"
            );
        }
        try {
            return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        } catch (PatternSyntaxException ex) {
            throw new InvalidPolicyException("Invalid regex syntax: " + ex.getDescription(), ex);
        }
    }
}
