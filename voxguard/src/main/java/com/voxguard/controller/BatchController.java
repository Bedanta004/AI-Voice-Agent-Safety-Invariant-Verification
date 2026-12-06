package com.voxguard.controller;

import com.voxguard.dto.BatchJobResponse;
import com.voxguard.entity.BatchJob;
import com.voxguard.exception.ResourceNotFoundException;
import com.voxguard.repository.BatchJobRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batches")
public class BatchController {

    private final BatchJobRepository batchJobRepository;

    public BatchController(BatchJobRepository batchJobRepository) {
        this.batchJobRepository = batchJobRepository;
    }

    @GetMapping("/{batchId}")
    public ResponseEntity<BatchJobResponse> getBatch(@PathVariable("batchId") String batchId) {
        BatchJob job = batchJobRepository.findById(batchId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch job not found: " + batchId));
        return ResponseEntity.ok(new BatchJobResponse(
            job.getBatchId(),
            job.getSource(),
            job.getTotalRequested(),
            job.getAcceptedCount(),
            job.getDuplicateCount(),
            job.getFailedCount(),
            job.getCompliantCount(),
            job.getNonCompliantCount(),
            job.getDurationMs(),
            job.getCreatedAt(),
            job.getNotes()
        ));
    }
}
