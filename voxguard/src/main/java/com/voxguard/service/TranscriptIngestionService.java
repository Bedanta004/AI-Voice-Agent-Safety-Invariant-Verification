package com.voxguard.service;

import com.voxguard.dto.BatchItemError;
import com.voxguard.dto.BatchProcessResponse;
import com.voxguard.dto.BatchTranscriptRequest;
import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.TranscriptSubmissionRequest;
import com.voxguard.entity.BatchJob;
import com.voxguard.entity.CallRecord;
import com.voxguard.entity.CallStatus;
import com.voxguard.entity.ViolationRecord;
import com.voxguard.exception.InvalidRequestException;
import com.voxguard.repository.BatchJobRepository;
import com.voxguard.repository.CallRecordRepository;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Handles idempotent single-call and duplicate-safe batch transcript ingestion.
 */
@Service
public class TranscriptIngestionService {

    private static final Logger log = LoggerFactory.getLogger(TranscriptIngestionService.class);
    private static final int MAX_REPORTED_ERRORS = 100;
    private static final int PERSIST_CHUNK_SIZE = 500;

    private final CallRecordRepository callRecordRepository;
    private final BatchJobRepository batchJobRepository;
    private final PolicyEngineService policyEngineService;
    private final RiskScoringService riskScoringService;
    private final Validator validator;
    private final TransactionTemplate transactionTemplate;
    private final EntityManager entityManager;
    private final int maxApiBatchSize;

    public TranscriptIngestionService(
        CallRecordRepository callRecordRepository,
        BatchJobRepository batchJobRepository,
        PolicyEngineService policyEngineService,
        RiskScoringService riskScoringService,
        Validator validator,
        PlatformTransactionManager transactionManager,
        EntityManager entityManager,
        @Value("${voxguard.batch.max-api-items:5000}") int maxApiBatchSize
    ) {
        this.callRecordRepository = callRecordRepository;
        this.batchJobRepository = batchJobRepository;
        this.policyEngineService = policyEngineService;
        this.riskScoringService = riskScoringService;
        this.validator = validator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.entityManager = entityManager;
        this.maxApiBatchSize = maxApiBatchSize;
    }

    /**
     * Ingests a single call transcript idempotently.
     * Re-submitting an existing callId returns the existing persisted result with duplicate=true.
     */
    public CallDetailResponse ingestSingle(TranscriptSubmissionRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }
        String normalizedCallId = request.callId().trim();

        Optional<CallRecord> existing = transactionTemplate.execute(
            status -> callRecordRepository.findWithViolationsByCallId(normalizedCallId)
        );
        if (existing != null && existing.isPresent()) {
            return CallMapper.toDetail(existing.get(), true);
        }

        CallRecord candidate = evaluateAndBuildRecord(
            new TranscriptSubmissionRequest(
                normalizedCallId,
                request.timestamp(),
                request.customerId().trim(),
                request.text()
            ),
            null,
            LocalDateTime.now()
        );

        try {
            CallRecord saved = transactionTemplate.execute(status -> callRecordRepository.saveAndFlush(candidate));
            return CallMapper.toDetail(saved, false);
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            // Concurrent duplicate submission raced between check and insert; return persisted winner.
            CallRecord winner = transactionTemplate.execute(
                status -> callRecordRepository.findWithViolationsByCallId(normalizedCallId)
                    .orElseThrow(() -> concurrentDuplicate)
            );
            return CallMapper.toDetail(winner, true);
        }
    }

    /**
     * Processes an API batch with per-item validation, duplicate detection, and chunked persistence.
     */
    public BatchProcessResponse ingestBatch(BatchTranscriptRequest request, String source) {
        if (request == null || request.transcripts() == null || request.transcripts().isEmpty()) {
            throw new InvalidRequestException("transcripts list must not be empty");
        }
        if (request.transcripts().size() > maxApiBatchSize) {
            throw new InvalidRequestException(
                "Batch size exceeds maximum limit of " + maxApiBatchSize + " items"
            );
        }

        long startNanos = System.nanoTime();
        String batchId = (request.batchId() != null && !request.batchId().isBlank())
            ? request.batchId().trim()
            : "BATCH-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        List<TranscriptSubmissionRequest> validCandidates = new ArrayList<>();
        List<BatchItemError> errors = new ArrayList<>();
        Set<String> seenInPayload = new HashSet<>();
        int duplicateCount = 0;
        int failedCount = 0;

        for (int i = 0; i < request.transcripts().size(); i++) {
            TranscriptSubmissionRequest item = request.transcripts().get(i);
            if (item == null) {
                failedCount++;
                recordError(errors, i, null, "Transcript item is null");
                continue;
            }
            Set<ConstraintViolation<TranscriptSubmissionRequest>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                failedCount++;
                String reason = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
                recordError(errors, i, item.callId(), reason);
                continue;
            }
            String callId = item.callId().trim();
            if (!seenInPayload.add(callId)) {
                duplicateCount++;
                continue;
            }
            validCandidates.add(new TranscriptSubmissionRequest(
                callId,
                item.timestamp(),
                item.customerId().trim(),
                item.text()
            ));
        }

        ChunkIngestionStats stats = processValidatedChunkList(validCandidates, batchId);
        duplicateCount += stats.duplicateCount();

        long durationMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        double callsPerSecond = Math.round((request.transcripts().size() * 1000.0 / durationMs) * 100.0) / 100.0;

        saveBatchJob(
            batchId,
            source,
            request.transcripts().size(),
            stats.acceptedCount(),
            duplicateCount,
            failedCount,
            stats.compliantCount(),
            stats.nonCompliantCount(),
            durationMs,
            null
        );

        return new BatchProcessResponse(
            batchId,
            source,
            request.transcripts().size(),
            stats.acceptedCount(),
            duplicateCount,
            failedCount,
            stats.compliantCount(),
            stats.nonCompliantCount(),
            durationMs,
            callsPerSecond,
            errors
        );
    }

    /**
     * Evaluates and persists a chunk of already-validated unique synthetic calls using Hibernate batching.
     */
    public ChunkIngestionStats processValidatedChunkList(
        List<TranscriptSubmissionRequest> items,
        String batchId
    ) {
        if (items.isEmpty()) {
            return new ChunkIngestionStats(0, 0, 0, 0, 0);
        }

        int accepted = 0;
        int duplicates = 0;
        int compliant = 0;
        int nonCompliant = 0;
        long totalViolations = 0;

        for (int offset = 0; offset < items.size(); offset += PERSIST_CHUNK_SIZE) {
            int end = Math.min(items.size(), offset + PERSIST_CHUNK_SIZE);
            List<TranscriptSubmissionRequest> slice = items.subList(offset, end);

            ChunkIngestionStats sliceStats = transactionTemplate.execute(status -> {
                List<String> sliceIds = slice.stream().map(TranscriptSubmissionRequest::callId).toList();
                Set<String> existingIds = new HashSet<>(callRecordRepository.findExistingCallIds(sliceIds));

                LocalDateTime now = LocalDateTime.now();
                List<CallRecord> toPersist = new ArrayList<>(slice.size());
                int sliceDupes = 0;
                int sliceCompliant = 0;
                int sliceNonCompliant = 0;
                long sliceViolations = 0;

                for (TranscriptSubmissionRequest item : slice) {
                    if (existingIds.contains(item.callId())) {
                        sliceDupes++;
                        continue;
                    }
                    CallRecord record = evaluateAndBuildRecord(item, batchId, now);
                    if (record.getStatus() == CallStatus.COMPLIANT) {
                        sliceCompliant++;
                    } else {
                        sliceNonCompliant++;
                    }
                    sliceViolations += record.getViolationCount();
                    toPersist.add(record);
                }

                if (!toPersist.isEmpty()) {
                    callRecordRepository.saveAll(toPersist);
                    entityManager.flush();
                    entityManager.clear();
                }

                return new ChunkIngestionStats(
                    toPersist.size(),
                    sliceDupes,
                    sliceCompliant,
                    sliceNonCompliant,
                    sliceViolations
                );
            });

            if (sliceStats != null) {
                accepted += sliceStats.acceptedCount();
                duplicates += sliceStats.duplicateCount();
                compliant += sliceStats.compliantCount();
                nonCompliant += sliceStats.nonCompliantCount();
                totalViolations += sliceStats.totalViolations();
            }
        }

        return new ChunkIngestionStats(accepted, duplicates, compliant, nonCompliant, totalViolations);
    }

    public void saveBatchJob(
        String batchId,
        String source,
        int totalRequested,
        int acceptedCount,
        int duplicateCount,
        int failedCount,
        int compliantCount,
        int nonCompliantCount,
        long durationMs,
        String notes
    ) {
        transactionTemplate.executeWithoutResult(status -> {
            BatchJob job = new BatchJob();
            job.setBatchId(batchId);
            job.setSource(source);
            job.setTotalRequested(totalRequested);
            job.setAcceptedCount(acceptedCount);
            job.setDuplicateCount(duplicateCount);
            job.setFailedCount(failedCount);
            job.setCompliantCount(compliantCount);
            job.setNonCompliantCount(nonCompliantCount);
            job.setDurationMs(durationMs);
            job.setCreatedAt(LocalDateTime.now());
            job.setNotes(notes);
            batchJobRepository.save(job);
        });
        log.info(
            "Recorded batch {} (source={}, requested={}, accepted={}, duplicates={}, failed={}, durationMs={})",
            batchId,
            source,
            totalRequested,
            acceptedCount,
            duplicateCount,
            failedCount,
            durationMs
        );
    }

    public CallRecord evaluateAndBuildRecord(
        TranscriptSubmissionRequest request,
        String batchId,
        LocalDateTime processedAt
    ) {
        List<PolicyMatch> matches = policyEngineService.evaluate(request.text());
        RiskScoringService.ScoringResult scoring = riskScoringService.score(matches);

        CallRecord record = new CallRecord();
        record.setCallId(request.callId());
        record.setCallTimestamp(request.timestamp());
        record.setCustomerId(request.customerId());
        record.setTranscriptText(request.text());
        record.setStatus(scoring.status());
        record.setRiskScore(scoring.riskScore());
        record.setHighestSeverity(scoring.highestSeverity());
        record.setViolationCount(scoring.violationCount());
        record.setProcessedAt(processedAt);
        record.setBatchId(batchId);

        for (PolicyMatch match : matches) {
            ViolationRecord vr = new ViolationRecord();
            vr.setRuleId(match.ruleId());
            vr.setRuleName(match.ruleName());
            vr.setDescription(match.description());
            vr.setSeverity(match.severity());
            vr.setCategory(match.category());
            vr.setRemediation(match.remediation());
            vr.setEvidenceSnippet(match.evidenceSnippet());
            vr.setMatchStart(match.matchStart());
            vr.setMatchEnd(match.matchEnd());
            vr.setRiskContribution(match.riskContribution());
            vr.setDetectedAt(processedAt);
            record.addViolation(vr);
        }

        return record;
    }

    private static void recordError(List<BatchItemError> errors, int index, String callId, String reason) {
        if (errors.size() < MAX_REPORTED_ERRORS) {
            errors.add(new BatchItemError(index, callId, reason));
        }
    }

    public record ChunkIngestionStats(
        int acceptedCount,
        int duplicateCount,
        int compliantCount,
        int nonCompliantCount,
        long totalViolations
    ) {
    }
}
