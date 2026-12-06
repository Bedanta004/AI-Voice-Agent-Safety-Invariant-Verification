package com.voxguard.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.dto.BenchmarkResult;
import com.voxguard.dto.TranscriptSubmissionRequest;
import com.voxguard.repository.CallRecordRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes repeatable, memory-bounded synthetic benchmarks against the live rule engine and H2 database.
 */
@Service
public class BenchmarkService {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkService.class);

    private final SyntheticTranscriptGenerator generator;
    private final TranscriptIngestionService ingestionService;
    private final CallRecordRepository callRecordRepository;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public BenchmarkService(
        SyntheticTranscriptGenerator generator,
        TranscriptIngestionService ingestionService,
        CallRecordRepository callRecordRepository,
        PlatformTransactionManager transactionManager,
        ObjectMapper objectMapper
    ) {
        this.generator = generator;
        this.ingestionService = ingestionService;
        this.callRecordRepository = callRecordRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.objectMapper = objectMapper;
    }

    public BenchmarkResult runBenchmark(
        int targetCalls,
        int chunkSize,
        long seed,
        String namespace,
        boolean resetNamespace,
        String outputFile
    ) {
        String safeNamespace = (namespace == null || namespace.isBlank()) ? "BENCH" : namespace.trim();
        if (resetNamespace) {
            String prefixPattern = safeNamespace + "-%";
            transactionTemplate.executeWithoutResult(status -> {
                callRecordRepository.deleteViolationsByCallIdPrefix(prefixPattern);
                callRecordRepository.deleteCallsByCallIdPrefix(prefixPattern);
            });
        }

        Random rng = new Random(seed);
        String batchId = "BENCH-" + safeNamespace + "-" + System.currentTimeMillis();

        int processedCalls = 0;
        int duplicateCalls = 0;
        int compliantCalls = 0;
        int nonCompliantCalls = 0;
        long totalViolations = 0;

        long startNanos = System.nanoTime();

        for (int offset = 0; offset < targetCalls; offset += chunkSize) {
            int currentChunk = Math.min(chunkSize, targetCalls - offset);
            List<TranscriptSubmissionRequest> chunk = new ArrayList<>(currentChunk);
            for (int i = 0; i < currentChunk; i++) {
                chunk.add(generator.generateOne(offset + i, safeNamespace, rng));
            }
            TranscriptIngestionService.ChunkIngestionStats stats =
                ingestionService.processValidatedChunkList(chunk, batchId);

            processedCalls += stats.acceptedCount();
            duplicateCalls += stats.duplicateCount();
            compliantCalls += stats.compliantCount();
            nonCompliantCalls += stats.nonCompliantCount();
            totalViolations += stats.totalViolations();
        }

        long durationNanos = System.nanoTime() - startNanos;
        double durationMs = Math.round((durationNanos / 1_000_000.0) * 100.0) / 100.0;
        double durationSeconds = Math.round((durationNanos / 1_000_000_000.0) * 1000.0) / 1000.0;
        double callsPerSecond = durationNanos > 0
            ? Math.round((targetCalls * 1_000_000_000.0 / durationNanos) * 100.0) / 100.0
            : 0.0;

        ingestionService.saveBatchJob(
            batchId,
            "BENCHMARK",
            targetCalls,
            processedCalls,
            duplicateCalls,
            0,
            compliantCalls,
            nonCompliantCalls,
            Math.max(1L, durationNanos / 1_000_000L),
            "seed=" + seed + ", namespace=" + safeNamespace
        );

        BenchmarkResult result = new BenchmarkResult(
            safeNamespace,
            targetCalls,
            processedCalls,
            duplicateCalls,
            0,
            compliantCalls,
            nonCompliantCalls,
            totalViolations,
            durationNanos,
            durationMs,
            durationSeconds,
            callsPerSecond,
            System.getProperty("java.version"),
            System.getProperty("os.name"),
            System.getProperty("os.arch"),
            Runtime.getRuntime().availableProcessors(),
            Runtime.getRuntime().maxMemory() / (1024 * 1024),
            LocalDateTime.now()
        );

        if (outputFile != null && !outputFile.isBlank()) {
            writeResultFile(Path.of(outputFile), result);
        }

        return result;
    }

    private void writeResultFile(Path path, BenchmarkResult result) {
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), result);
        } catch (IOException ex) {
            log.warn("Could not write benchmark output file {}", path, ex);
        }
    }
}
