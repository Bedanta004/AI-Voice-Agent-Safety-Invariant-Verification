package com.voxguard.service;

import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.CallSummaryResponse;
import com.voxguard.dto.ViolationResponse;
import com.voxguard.entity.CallRecord;
import com.voxguard.entity.ViolationRecord;
import java.util.List;

public final class CallMapper {

    private CallMapper() {
    }

    public static CallSummaryResponse toSummary(CallRecord record) {
        return new CallSummaryResponse(
            record.getCallId(),
            record.getCallTimestamp(),
            record.getCustomerId(),
            record.getStatus(),
            record.getRiskScore(),
            record.getHighestSeverity(),
            record.getViolationCount(),
            record.getProcessedAt(),
            record.getBatchId()
        );
    }

    public static CallDetailResponse toDetail(CallRecord record, boolean duplicate) {
        List<ViolationResponse> violations = record.getViolations().stream()
            .map(CallMapper::toViolation)
            .toList();
        return new CallDetailResponse(
            record.getCallId(),
            record.getCallTimestamp(),
            record.getCustomerId(),
            record.getTranscriptText(),
            record.getStatus(),
            record.getRiskScore(),
            record.getHighestSeverity(),
            record.getViolationCount(),
            record.getProcessedAt(),
            record.getBatchId(),
            duplicate,
            violations
        );
    }

    public static ViolationResponse toViolation(ViolationRecord v) {
        return new ViolationResponse(
            v.getId(),
            v.getRuleId(),
            v.getRuleName(),
            v.getDescription(),
            v.getSeverity(),
            v.getCategory(),
            v.getRemediation(),
            v.getEvidenceSnippet(),
            v.getMatchStart(),
            v.getMatchEnd(),
            v.getRiskContribution(),
            v.getDetectedAt()
        );
    }
}
