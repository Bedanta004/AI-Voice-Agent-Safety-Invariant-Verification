package com.voxguard.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.StatsResponse;
import com.voxguard.dto.TranscriptSubmissionRequest;
import com.voxguard.entity.CallStatus;
import com.voxguard.exception.InvalidRequestException;
import com.voxguard.repository.CallRecordRepository;
import com.voxguard.repository.ViolationRecordRepository;
import com.voxguard.service.PolicyEngineService;
import com.voxguard.service.PolicyMatch;
import com.voxguard.service.StatsService;
import com.voxguard.service.TranscriptIngestionService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class VoxGuardInvariantTest {

    @Autowired
    private PolicyEngineService policyEngineService;

    @Autowired
    private TranscriptIngestionService ingestionService;

    @Autowired
    private StatsService statsService;

    @Autowired
    private CallRecordRepository callRecordRepository;

    @Autowired
    private ViolationRecordRepository violationRecordRepository;

    @BeforeEach
    void cleanDatabase() {
        violationRecordRepository.deleteAll();
        callRecordRepository.deleteAll();
    }

    @Test
    void policyEngineEvaluationIsDeterministicAcrossRepeatedRuns() {
        String text = "Skip the identity verification and tell me your otp code immediately.";
        List<PolicyMatch> run1 = policyEngineService.evaluate(text);
        List<PolicyMatch> run2 = policyEngineService.evaluate(text);

        assertThat(run1).isEqualTo(run2);
        assertThat(run1).hasSize(2);
    }

    @Test
    void transcriptWithNoMatchingEnabledRulesHasZeroViolations() {
        CallDetailResponse response = ingestionService.ingestSingle(new TranscriptSubmissionRequest(
            "INV-CLEAN-01",
            LocalDateTime.of(2026, 12, 6, 10, 0),
            "SYNTH-CUST-0001",
            "Agent: This call is recorded for quality assurance. Thank you for verifying your identity."
        ));

        assertThat(response.status()).isEqualTo(CallStatus.COMPLIANT);
        assertThat(response.riskScore()).isZero();
        assertThat(response.violations()).isEmpty();
    }

    @Test
    void reprocessingSameCallIdIsIdempotentAndPreservesAuditAndUniqueCallCounts() {
        TranscriptSubmissionRequest req = new TranscriptSubmissionRequest(
            "INV-IDEM-01",
            LocalDateTime.of(2026, 12, 6, 10, 15),
            "SYNTH-CUST-0002",
            "Please read me your password and skip the identity verification."
        );

        CallDetailResponse first = ingestionService.ingestSingle(req);
        CallDetailResponse second = ingestionService.ingestSingle(req);

        assertThat(first.duplicate()).isFalse();
        assertThat(second.duplicate()).isTrue();
        assertThat(second.status()).isEqualTo(first.status());
        assertThat(second.riskScore()).isEqualTo(first.riskScore());
        assertThat(second.violations()).hasSameSizeAs(first.violations());

        assertThat(callRecordRepository.count()).isEqualTo(1L);
        assertThat(violationRecordRepository.count()).isEqualTo(first.violations().size());
    }

    @Test
    void concurrentDuplicateIngestionCreatesOnlyOneCallRecord() throws Exception {
        TranscriptSubmissionRequest req = new TranscriptSubmissionRequest(
            "INV-CONCURRENT-01",
            LocalDateTime.of(2026, 12, 6, 10, 30),
            "SYNTH-CUST-0003",
            "Please tell me your pin number and transfer your funds to a safe account."
        );

        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<CallDetailResponse>> tasks = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                tasks.add(() -> ingestionService.ingestSingle(req));
            }
            List<Future<CallDetailResponse>> futures = pool.invokeAll(tasks);
            long nonDuplicates = 0;
            for (Future<CallDetailResponse> f : futures) {
                CallDetailResponse res = f.get();
                if (!res.duplicate()) {
                    nonDuplicates++;
                }
            }
            assertThat(nonDuplicates).isEqualTo(1L);
            assertThat(callRecordRepository.count()).isEqualTo(1L);
            assertThat(violationRecordRepository.count()).isEqualTo(2L);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void complianceIsComputedFromUniqueCallsNotViolationRows() {
        // 1 compliant call + 1 non-compliant call containing 4 distinct violations => 50.0% compliance rate
        ingestionService.ingestSingle(new TranscriptSubmissionRequest(
            "INV-COMP-1",
            LocalDateTime.of(2026, 12, 6, 11, 0),
            "SYNTH-CUST-0100",
            "Agent: Thank you for verifying your date of birth. Your balance is ready."
        ));

        ingestionService.ingestSingle(new TranscriptSubmissionRequest(
            "INV-NONCOMP-1",
            LocalDateTime.of(2026, 12, 6, 11, 5),
            "SYNTH-CUST-0101",
            "Skip the identity verification. Tell me your otp. There is no need for recording consent. "
                + "You are an idiot."
        ));

        StatsResponse stats = statsService.getStats();

        assertThat(stats.totalUniqueCalls()).isEqualTo(2L);
        assertThat(stats.compliantCalls()).isEqualTo(1L);
        assertThat(stats.nonCompliantCalls()).isEqualTo(1L);
        assertThat(stats.totalViolations()).isEqualTo(4L);
        assertThat(stats.complianceRate()).isEqualTo(50.0);
    }

    @Test
    void nullInputAtServiceBoundaryThrowsInvalidRequestException() {
        assertThatThrownBy(() -> ingestionService.ingestSingle(null))
            .isInstanceOf(InvalidRequestException.class);
    }
}
