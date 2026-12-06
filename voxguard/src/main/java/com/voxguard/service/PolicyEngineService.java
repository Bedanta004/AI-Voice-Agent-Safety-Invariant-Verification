package com.voxguard.service;

import com.voxguard.util.EvidenceMasker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Thread-safe deterministic policy evaluation engine.
 */
@Service
public class PolicyEngineService {

    private final PolicyRegistry policyRegistry;
    private final int maxTranscriptLength;
    private final int maxEvidenceLength;
    private final int maxMatchesPerRule;

    public PolicyEngineService(
        PolicyRegistry policyRegistry,
        @Value("${voxguard.transcript.max-length:16000}") int maxTranscriptLength,
        @Value("${voxguard.evidence.max-length:200}") int maxEvidenceLength,
        @Value("${voxguard.policy.max-matches-per-rule:25}") int maxMatchesPerRule
    ) {
        this.policyRegistry = policyRegistry;
        this.maxTranscriptLength = maxTranscriptLength;
        this.maxEvidenceLength = maxEvidenceLength;
        this.maxMatchesPerRule = maxMatchesPerRule;
    }

    /**
     * Evaluates the given transcript against the currently active configured rules.
     */
    public List<PolicyMatch> evaluate(String transcriptText) {
        return evaluate(transcriptText, policyRegistry.getActiveRules());
    }

    /**
     * Evaluates the given transcript against an explicit list of compiled rules.
     * Safe for concurrent invocations because each call creates local Matcher instances.
     */
    public List<PolicyMatch> evaluate(String transcriptText, List<CompiledPolicyRule> rules) {
        if (transcriptText == null || transcriptText.isBlank() || rules == null || rules.isEmpty()) {
            return List.of();
        }
        String boundedText = transcriptText.length() > maxTranscriptLength
            ? transcriptText.substring(0, maxTranscriptLength)
            : transcriptText;

        List<PolicyMatch> matches = new ArrayList<>();
        for (CompiledPolicyRule rule : rules) {
            if (!rule.isActive()) {
                continue;
            }
            PolicyRuleDefinition def = rule.definition();
            Matcher matcher = rule.compiledPattern().matcher(boundedText);
            int ruleMatchCount = 0;
            while (matcher.find() && ruleMatchCount < maxMatchesPerRule) {
                int start = matcher.start();
                int end = matcher.end();
                if (end <= start) {
                    // Guard against zero-length matches causing infinite progression edge cases
                    continue;
                }
                String rawSnippet = boundedText.substring(start, end);
                String safeSnippet = EvidenceMasker.sanitizeEvidence(rawSnippet, maxEvidenceLength);
                matches.add(new PolicyMatch(
                    def.ruleId(),
                    def.name(),
                    def.description(),
                    def.severity(),
                    def.category(),
                    def.remediation(),
                    safeSnippet,
                    start,
                    end,
                    def.severity().getWeight()
                ));
                ruleMatchCount++;
            }
        }

        matches.sort(Comparator.comparingInt(PolicyMatch::matchStart).thenComparing(PolicyMatch::ruleId));
        return matches;
    }
}
