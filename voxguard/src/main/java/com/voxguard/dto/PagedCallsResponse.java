package com.voxguard.dto;

import java.util.List;

public record PagedCallsResponse(
    List<CallSummaryResponse> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean first,
    boolean last
) {
}
