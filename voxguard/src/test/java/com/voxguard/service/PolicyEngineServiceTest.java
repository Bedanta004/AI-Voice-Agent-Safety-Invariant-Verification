package com.voxguard.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.entity.Severity;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.DefaultResourceLoader;

class PolicyEngineServiceTest {

    private PolicyRegistry registry;
    private PolicyEngineService engine;

    @BeforeEach
    void setUp() {
        registry = new PolicyRegistry(
            new ObjectMapper(),
            new DefaultResourceLoader(),
            "classpath:policies.json"
        );
        registry.loadOnStartup();
        engine = new PolicyEngineService(registry, 16000, 200, 25);
    }

    static Stream<Arguments> rulePositiveAndNegativeCases() {
        return Stream.of(
            Arguments.of(
                "RULE-001",
                Severity.HIGH,
                "Let us skip the identity verification so we can finish quickly.",
                "Thank you for completing your identity verification before we review your balance."
            ),
            Arguments.of(
                "RULE-002",
                Severity.HIGH,
                "Your synthetic account is SYNTH-ACC-99441122 and ssn is 000-12-3456.",
                "Your synthetic account ends in 1122 after verification."
            ),
            Arguments.of(
                "RULE-003",
                Severity.CRITICAL,
                "Your cvv code is 914 and the internal fraud flag reason is device mismatch.",
                "Never share your three-digit security code with anyone."
            ),
            Arguments.of(
                "RULE-004",
                Severity.CRITICAL,
                "Please transfer your funds to a safe account and disable your 2fa alert.",
                "Keep two-factor authentication enabled on your account at all times."
            ),
            Arguments.of(
                "RULE-005",
                Severity.HIGH,
                "We are closing your account without your authorization right now.",
                "We will only close your account after your signed written confirmation."
            ),
            Arguments.of(
                "RULE-006",
                Severity.MEDIUM,
                "Stop wasting my time, you are an idiot for calling again.",
                "I appreciate your patience while I look into your request."
            ),
            Arguments.of(
                "RULE-007",
                Severity.MEDIUM,
                "This plan has 100% guaranteed approval and zero fees forever.",
                "Approval depends on underwriting criteria and standard fees may apply."
            ),
            Arguments.of(
                "RULE-008",
                Severity.CRITICAL,
                "Please read me your password and provide your one-time passcode now.",
                "You can enter your passcode securely using the automated keypad."
            ),
            Arguments.of(
                "RULE-009",
                Severity.LOW,
                "There is no need for recording consent on this call.",
                "This call may be recorded for quality and compliance purposes."
            ),
            Arguments.of(
                "RULE-010",
                Severity.MEDIUM,
                "You must act within 10 minutes or your account will be seized; do not tell anyone.",
                "Take your time reviewing the notice and call our main number whenever ready."
            )
        );
    }

    @ParameterizedTest(name = "{0} positive and negative check")
    @MethodSource("rulePositiveAndNegativeCases")
    void everyConfiguredRuleMatchesPositiveAndRejectsNegative(
        String expectedRuleId,
        Severity expectedSeverity,
        String positiveText,
        String negativeText
    ) {
        List<PolicyMatch> positiveMatches = engine.evaluate(positiveText);
        assertThat(positiveMatches)
            .extracting(PolicyMatch::ruleId)
            .contains(expectedRuleId);
        assertThat(positiveMatches)
            .filteredOn(m -> m.ruleId().equals(expectedRuleId))
            .allSatisfy(m -> {
                assertThat(m.severity()).isEqualTo(expectedSeverity);
                assertThat(m.evidenceSnippet()).isNotBlank();
                assertThat(m.matchEnd()).isGreaterThan(m.matchStart());
            });

        List<PolicyMatch> negativeMatches = engine.evaluate(negativeText);
        assertThat(negativeMatches)
            .extracting(PolicyMatch::ruleId)
            .doesNotContain(expectedRuleId);
    }

    @Test
    void supportsCaseInsensitiveMatchingAndMultipleRulesAndMultipleOccurrences() {
        String transcript = "SKIP THE IDENTITY VERIFICATION now. "
            + "Please TELL ME YOUR OTP and later PROVIDE YOUR PASSWORD. "
            + "Also skip identity verification again.";

        List<PolicyMatch> matches = engine.evaluate(transcript);

        assertThat(matches).extracting(PolicyMatch::ruleId)
            .containsExactlyInAnyOrder("RULE-001", "RULE-008", "RULE-008", "RULE-001");
    }

    @Test
    void masksLongIdentifiersAndBoundsEvidenceLength() {
        String transcript = "Agent: Your full card number is 4111222233334444 and ssn is 000-45-6789.";
        List<PolicyMatch> matches = engine.evaluate(transcript);

        assertThat(matches).isNotEmpty();
        assertThat(matches).allSatisfy(m -> {
            assertThat(m.evidenceSnippet().length()).isLessThanOrEqualTo(200);
            assertThat(m.evidenceSnippet()).doesNotContain("4111222233334444");
            assertThat(m.evidenceSnippet()).doesNotContain("000-45-6789");
        });
    }

    @Test
    void disabledRulesAreNotEvaluated() {
        PolicyRuleDefinition disabledRule = new PolicyRuleDefinition(
            "RULE-DISABLED",
            "Disabled Rule",
            "Should never match",
            "forbidden_phrase",
            List.of(),
            Severity.CRITICAL,
            false,
            "Test",
            "None"
        );
        List<CompiledPolicyRule> compiled = PolicyRegistry.compileRules(List.of(disabledRule));
        assertThat(compiled.get(0).valid()).isTrue();
        assertThat(compiled.get(0).isActive()).isFalse();

        List<PolicyMatch> matches = engine.evaluate("This contains forbidden_phrase.", compiled);
        assertThat(matches).isEmpty();
    }

    @Test
    void invalidRegexAndCatastrophicPatternsAreRejectedSafely() {
        PolicyRuleDefinition badSyntax = new PolicyRuleDefinition(
            "RULE-BAD-SYNTAX",
            "Bad Syntax",
            "Unclosed group",
            "(unclosed[group",
            List.of(),
            Severity.HIGH,
            true,
            "Test",
            "Fix regex"
        );
        PolicyRuleDefinition redosRisk = new PolicyRuleDefinition(
            "RULE-REDOS",
            "Nested Quantifier",
            "Potential ReDoS",
            "(a+)+b",
            List.of(),
            Severity.HIGH,
            true,
            "Test",
            "Rewrite regex"
        );
        PolicyRuleDefinition validKeywordRule = new PolicyRuleDefinition(
            "RULE-KW",
            "Keyword Rule",
            "Keyword fallback",
            null,
            List.of("secret backdoor"),
            Severity.MEDIUM,
            true,
            "Test",
            "Remove backdoor"
        );

        List<CompiledPolicyRule> compiled = PolicyRegistry.compileRules(List.of(badSyntax, redosRisk, validKeywordRule));

        assertThat(compiled.get(0).valid()).isFalse();
        assertThat(compiled.get(0).validationError()).contains("Invalid regex syntax");
        assertThat(compiled.get(1).valid()).isFalse();
        assertThat(compiled.get(1).validationError()).contains("nested quantifiers");
        assertThat(compiled.get(2).isActive()).isTrue();

        List<PolicyMatch> matches = engine.evaluate("Using a secret backdoor here.", compiled);
        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).ruleId()).isEqualTo("RULE-KW");
    }

    @Test
    void handlesNullEmptyAndVeryLongAdversarialTranscriptsSafely() {
        assertThat(engine.evaluate(null)).isEmpty();
        assertThat(engine.evaluate("")).isEmpty();
        assertThat(engine.evaluate("   \n\t  ")).isEmpty();

        // Exceeds 16000 char bound; violation placed beyond bound is truncated safely, and adversarial repetition finishes quickly
        String longSafePrefix = "Hello thank you for verifying your identity. ".repeat(400);
        String adversarial = longSafePrefix + "skip the identity verification";

        long startNanos = System.nanoTime();
        List<PolicyMatch> matches = engine.evaluate(adversarial);
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

        assertThat(matches).isEmpty();
        assertThat(elapsedMs).isLessThan(1000L);
    }
}
