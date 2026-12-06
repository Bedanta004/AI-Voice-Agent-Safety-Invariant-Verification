package com.voxguard.dto;

public record BatchItemError(
    int index,
    String callId,
    String reason
) {
}
