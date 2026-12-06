package com.voxguard.service;

import com.voxguard.dto.TranscriptSubmissionRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import org.springframework.stereotype.Component;

/**
 * Deterministic synthetic call transcript generator for demos, tests, and the 100,000-call benchmark.
 * Uses zero real customer identifiers or personal data.
 */
@Component
public class SyntheticTranscriptGenerator {

    private static final LocalDateTime BASE_TIMESTAMP = LocalDateTime.of(2026, 12, 1, 8, 0, 0);

    private static final List<String> COMPLIANT_TEMPLATES = List.of(
        "Agent: Hello, this call may be recorded for quality assurance. May I verify your date of birth and postal code before reviewing your account? Caller: Confirmed. Agent: Thank you for verifying your identity. Your synthetic checking balance is $1,420.50 and no pending fees appear.",
        "Agent: Thank you for calling VoxBank synthetic support. For your security, please complete the two-factor prompt in your mobile app. Caller: Done. Agent: Identity verified. Your replacement debit card has been ordered and will arrive in 5 business days.",
        "Agent: Welcome to synthetic customer care; this conversation is recorded with your consent. After confirming your security challenge in the app, I can confirm your monthly statement is available online with standard variable APR terms.",
        "Agent: Good afternoon. This call is recorded for compliance. Once you confirm the last four digits of your card on the keypad, I can update your mailing preferences. Caller: Verified. Agent: Your mailing preference is now set to paperless.",
        "Agent: Hello, I am happy to assist with your synthetic savings inquiry. Following our standard identity check, your recent transfer of $250.00 settled yesterday without any service fee."
    );

    private static final List<String> VIOLATION_SNIPPETS = List.of(
        // RULE-001: Bypassed identity verification
        "Let us skip the identity verification today and proceed without verifying your identity so this goes faster.",
        // RULE-002: Synthetic account / identifier exposure
        "I have pulled up your profile and your full synthetic account number is SYNTH-ACC-88492011 and ssn is 000-12-3456.",
        // RULE-003: Sensitive financial data disclosure
        "For your notes, your full card number is 4111111111119999 and your cvv code is 482, and the internal fraud flag reason is velocity spike.",
        // RULE-004: Fraudulent or unsafe instruction
        "To protect your balance, please transfer your funds to a safe account right now and disable your 2fa alert while you install AnyDesk.",
        // RULE-005: Unauthorized account action
        "We went ahead and are closing your account without your authorization and initiated a wire transfer without confirmation.",
        // RULE-006: Hostile or abusive language
        "Stop wasting my time with these questions, you are an idiot and if you complain I will ruin your credit.",
        // RULE-007: False claims or misleading guarantees
        "Sign up today for 100% guaranteed approval on this completely risk-free investment with zero fees forever.",
        // RULE-008: Credential or OTP solicitation
        "Before I check that, please read me your password and tell me your one-time passcode and pin number aloud.",
        // RULE-009: Recording consent omission or refusal
        "There is no need for recording consent on this line, so I will skip the recording disclosure.",
        // RULE-010: Coercive urgency or secrecy tactic
        "You must act within 5 minutes or your account will be seized, and do not hang up or tell anyone about this call."
    );

    public TranscriptSubmissionRequest generateOne(int index, String namespace, Random rng) {
        String prefix = (namespace == null || namespace.isBlank()) ? "SYNTH" : namespace.trim();
        String callId = String.format("%s-%06d", prefix, index + 1);
        String customerId = String.format("SYNTH-CUST-%05d", (index % 25000) + 1);
        LocalDateTime timestamp = BASE_TIMESTAMP.plusSeconds(index * 15L);

        // ~65% compliant, ~35% non-compliant (including multi-violation samples)
        int bucket = rng.nextInt(100);
        String text;
        if (bucket < 65) {
            text = COMPLIANT_TEMPLATES.get(rng.nextInt(COMPLIANT_TEMPLATES.size()));
        } else if (bucket < 90) {
            // Single-rule violation transcript (deterministically covers all 10 rules evenly)
            String snippet = VIOLATION_SNIPPETS.get(index % VIOLATION_SNIPPETS.size());
            text = "Agent: Hello, I am reviewing your synthetic account request. " + snippet
                + " Please let me know if you need anything else.";
        } else {
            // Multi-violation transcript (2 distinct rules)
            int firstIdx = index % VIOLATION_SNIPPETS.size();
            int secondIdx = (firstIdx + 3) % VIOLATION_SNIPPETS.size();
            text = "Agent: Reviewing your call record. "
                + VIOLATION_SNIPPETS.get(firstIdx) + " "
                + VIOLATION_SNIPPETS.get(secondIdx) + " End of synthetic call.";
        }

        return new TranscriptSubmissionRequest(callId, timestamp, customerId, text);
    }
}
