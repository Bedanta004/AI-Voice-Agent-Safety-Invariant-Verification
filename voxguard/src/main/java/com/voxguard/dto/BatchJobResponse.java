package com.voxguard.dto;

import java.time.LocalDateTime;

public record BatchJobResponse(
    String batchId,
    String source,
    int totalRequested,
    int acceptedCount,
    int duplicateCount,
    int failedCount,
    int compliantCount,
    int nonCompliantCount,
    long durationMs,
    LocalDateTime createdAt,
    String notes
) {
}
