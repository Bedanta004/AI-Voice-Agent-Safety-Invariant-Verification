package com.voxguard.dto;

import java.util.List;

public record BatchProcessResponse(
    String batchId,
    String source,
    int totalRequested,
    int acceptedCount,
    int duplicateCount,
    int failedCount,
    int compliantCount,
    int nonCompliantCount,
    long durationMs,
    double callsPerSecond,
    List<BatchItemError> errors
) {
}
