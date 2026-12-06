package com.voxguard.dto;

import java.time.LocalDateTime;

public record HealthResponse(
    String status,
    String service,
    LocalDateTime timestamp,
    int activePolicies,
    long totalCallsStored
) {
}
