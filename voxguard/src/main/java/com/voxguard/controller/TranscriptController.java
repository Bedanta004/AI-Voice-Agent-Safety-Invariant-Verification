package com.voxguard.controller;

import com.voxguard.dto.BatchProcessResponse;
import com.voxguard.dto.BatchTranscriptRequest;
import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.DemoGenerateRequest;
import com.voxguard.dto.TranscriptSubmissionRequest;
import com.voxguard.service.SyntheticTranscriptGenerator;
import com.voxguard.service.TranscriptIngestionService;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TranscriptController {

    private static final int DEMO_CHUNK_SIZE = 1000;

    private final TranscriptIngestionService ingestionService;
    private final SyntheticTranscriptGenerator generator;

    public TranscriptController(
        TranscriptIngestionService ingestionService,
        SyntheticTranscriptGenerator generator
    ) {
        this.ingestionService = ingestionService;
        this.generator = generator;
    }

    @PostMapping("/transcripts")
    public ResponseEntity<CallDetailResponse> submitTranscript(
        @Valid @RequestBody TranscriptSubmissionRequest request
    ) {
        CallDetailResponse result = ingestionService.ingestSingle(request);
        HttpStatus status = result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result);
    }

    @PostMapping("/transcripts/batch")
    public ResponseEntity<BatchProcessResponse> submitBatch(
        @Valid @RequestBody BatchTranscriptRequest request
    ) {
        BatchProcessResponse response = ingestionService.ingestBatch(request, "API_BATCH");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/demo/generate")
    public ResponseEntity<BatchProcessResponse> generateDemoCalls(
        @Valid @RequestBody(required = false) DemoGenerateRequest request
    ) {
        int count = (request != null) ? request.count() : 100;
        long seed = (request != null && request.seed() != null) ? request.seed() : System.currentTimeMillis();
        String namespace = (request != null && request.namespace() != null && !request.namespace().isBlank())
            ? request.namespace().trim()
            : "DEMO-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String batchId = "DEMO-BATCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        long startNanos = System.nanoTime();
        Random rng = new Random(seed);

        int accepted = 0;
        int duplicates = 0;
        int compliant = 0;
        int nonCompliant = 0;

        for (int offset = 0; offset < count; offset += DEMO_CHUNK_SIZE) {
            int currentSize = Math.min(DEMO_CHUNK_SIZE, count - offset);
            List<TranscriptSubmissionRequest> chunk = new ArrayList<>(currentSize);
            for (int i = 0; i < currentSize; i++) {
                chunk.add(generator.generateOne(offset + i, namespace, rng));
            }
            TranscriptIngestionService.ChunkIngestionStats stats =
                ingestionService.processValidatedChunkList(chunk, batchId);
            accepted += stats.acceptedCount();
            duplicates += stats.duplicateCount();
            compliant += stats.compliantCount();
            nonCompliant += stats.nonCompliantCount();
        }

        long durationMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        double callsPerSecond = Math.round((count * 1000.0 / durationMs) * 100.0) / 100.0;

        ingestionService.saveBatchJob(
            batchId,
            "SYNTHETIC_DEMO",
            count,
            accepted,
            duplicates,
            0,
            compliant,
            nonCompliant,
            durationMs,
            "namespace=" + namespace
        );

        return ResponseEntity.ok(new BatchProcessResponse(
            batchId,
            "SYNTHETIC_DEMO",
            count,
            accepted,
            duplicates,
            0,
            compliant,
            nonCompliant,
            durationMs,
            callsPerSecond,
            List.of()
        ));
    }
}
