package com.voxguard.service;

import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.CallSummaryResponse;
import com.voxguard.dto.PagedCallsResponse;
import com.voxguard.entity.CallRecord;
import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import com.voxguard.exception.InvalidRequestException;
import com.voxguard.exception.ResourceNotFoundException;
import com.voxguard.repository.CallRecordRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Query service for paginated call search, filtering, and single-call detail inspection.
 */
@Service
public class CallQueryService {

    public static final int MAX_PAGE_SIZE = 100;

    private final CallRecordRepository callRecordRepository;

    public CallQueryService(CallRecordRepository callRecordRepository) {
        this.callRecordRepository = callRecordRepository;
    }

    @Transactional(readOnly = true)
    public PagedCallsResponse searchCalls(
        int page,
        int size,
        String search,
        CallStatus status,
        Severity severity
    ) {
        if (page < 0) {
            throw new InvalidRequestException("page must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }

        String searchPattern = null;
        if (search != null && !search.isBlank()) {
            String sanitized = search.trim().toLowerCase();
            if (sanitized.length() > 120) {
                throw new InvalidRequestException("search query must not exceed 120 characters");
            }
            searchPattern = "%" + sanitized + "%";
        }

        PageRequest pageable = PageRequest.of(
            page,
            size,
            Sort.by(Sort.Direction.DESC, "callTimestamp").and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Page<CallRecord> resultPage = callRecordRepository.searchCalls(status, severity, searchPattern, pageable);
        List<CallSummaryResponse> content = resultPage.getContent().stream()
            .map(CallMapper::toSummary)
            .toList();

        return new PagedCallsResponse(
            content,
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages(),
            resultPage.isFirst(),
            resultPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public CallDetailResponse getCallByCallId(String callId) {
        if (callId == null || callId.isBlank()) {
            throw new InvalidRequestException("callId is required");
        }
        CallRecord record = callRecordRepository.findWithViolationsByCallId(callId.trim())
            .orElseThrow(() -> new ResourceNotFoundException("Call not found: " + callId));
        return CallMapper.toDetail(record, false);
    }
}
