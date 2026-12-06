package com.voxguard.dto;

import java.time.LocalDateTime;

public record BenchmarkResult(
    String namespace,
    int targetCalls,
    int processedCalls,
    int duplicateCalls,
    int failedCalls,
    int compliantCalls,
    int nonCompliantCalls,
    long totalViolations,
    long durationNanos,
    double durationMs,
    double durationSeconds,
    double callsPerSecond,
    String javaVersion,
    String osName,
    String osArch,
    int availableProcessors,
    long maxHeapMb,
    LocalDateTime executedAt
) {
}
