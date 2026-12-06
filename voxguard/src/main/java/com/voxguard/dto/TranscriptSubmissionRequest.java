package com.voxguard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record TranscriptSubmissionRequest(
    @NotBlank(message = "callId is required")
    @Size(max = 64, message = "callId must not exceed 64 characters")
    String callId,

    @NotNull(message = "timestamp is required")
    LocalDateTime timestamp,

    @NotBlank(message = "customerId is required")
    @Size(max = 64, message = "customerId must not exceed 64 characters")
    String customerId,

    @NotBlank(message = "text is required")
    @Size(max = 16000, message = "transcript text must not exceed 16000 characters")
    String text
) {
}
