package com.voxguard.dto;

import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import java.time.LocalDateTime;

public record CallSummaryResponse(
    String callId,
    LocalDateTime timestamp,
    String customerId,
    CallStatus status,
    int riskScore,
    Severity highestSeverity,
    int violationCount,
    LocalDateTime processedAt,
    String batchId
) {
}
