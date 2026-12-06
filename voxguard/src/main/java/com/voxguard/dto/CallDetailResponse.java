package com.voxguard.dto;

import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import java.time.LocalDateTime;
import java.util.List;

public record CallDetailResponse(
    String callId,
    LocalDateTime timestamp,
    String customerId,
    String transcriptText,
    CallStatus status,
    int riskScore,
    Severity highestSeverity,
    int violationCount,
    LocalDateTime processedAt,
    String batchId,
    boolean duplicate,
    List<ViolationResponse> violations
) {
}
