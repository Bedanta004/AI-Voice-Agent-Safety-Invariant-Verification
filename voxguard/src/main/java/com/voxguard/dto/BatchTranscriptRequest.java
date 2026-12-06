package com.voxguard.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Batch submission request. Individual items are validated per-record so valid
 * entries can still succeed while invalid entries are reported explicitly.
 */
public record BatchTranscriptRequest(
    @Size(max = 64, message = "batchId must not exceed 64 characters")
    String batchId,

    @NotEmpty(message = "transcripts list must not be empty")
    @Size(max = 5000, message = "batch size must not exceed 5000 transcripts per request")
    List<TranscriptSubmissionRequest> transcripts
) {
}
