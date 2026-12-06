package com.voxguard.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record DemoGenerateRequest(
    @Min(value = 1, message = "count must be at least 1")
    @Max(value = 100000, message = "count must not exceed 100000")
    int count,

    Long seed,

    String namespace
) {
}
