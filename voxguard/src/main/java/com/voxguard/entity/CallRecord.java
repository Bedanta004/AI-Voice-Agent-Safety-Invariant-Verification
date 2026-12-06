package com.voxguard.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Persisted voice-call record with computed compliance status and risk summary.
 */
@Entity
@Table(
    name = "call_records",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_call_records_call_id", columnNames = "call_id")
    },
    indexes = {
        @Index(name = "idx_call_records_timestamp", columnList = "call_timestamp"),
        @Index(name = "idx_call_records_status", columnList = "status"),
        @Index(name = "idx_call_records_highest_severity", columnList = "highest_severity"),
        @Index(name = "idx_call_records_customer_id", columnList = "customer_id"),
        @Index(name = "idx_call_records_batch_id", columnList = "batch_id"),
        @Index(name = "idx_call_records_processed_at", columnList = "processed_at")
    }
)
public class CallRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "call_record_seq")
    @SequenceGenerator(name = "call_record_seq", sequenceName = "call_record_seq", allocationSize = 500)
    private Long id;

    @Column(name = "call_id", nullable = false, length = 64)
    private String callId;

    @Column(name = "call_timestamp", nullable = false)
    private LocalDateTime callTimestamp;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "transcript_text", nullable = false, length = 20000)
    private String transcriptText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CallStatus status;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "highest_severity", length = 20)
    private Severity highestSeverity;

    @Column(name = "violation_count", nullable = false)
    private int violationCount;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    @Column(name = "batch_id", length = 64)
    private String batchId;

    @OneToMany(mappedBy = "callRecord", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("matchStart ASC, id ASC")
    private List<ViolationRecord> violations = new ArrayList<>();

    public void addViolation(ViolationRecord violation) {
        violations.add(violation);
        violation.setCallRecord(this);
    }

    public Long getId() {
        return id;
    }

    public String getCallId() {
        return callId;
    }

    public void setCallId(String callId) {
        this.callId = callId;
    }

    public LocalDateTime getCallTimestamp() {
        return callTimestamp;
    }

    public void setCallTimestamp(LocalDateTime callTimestamp) {
        this.callTimestamp = callTimestamp;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getTranscriptText() {
        return transcriptText;
    }

    public void setTranscriptText(String transcriptText) {
        this.transcriptText = transcriptText;
    }

    public CallStatus getStatus() {
        return status;
    }

    public void setStatus(CallStatus status) {
        this.status = status;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(int riskScore) {
        this.riskScore = riskScore;
    }

    public Severity getHighestSeverity() {
        return highestSeverity;
    }

    public void setHighestSeverity(Severity highestSeverity) {
        this.highestSeverity = highestSeverity;
    }

    public int getViolationCount() {
        return violationCount;
    }

    public void setViolationCount(int violationCount) {
        this.violationCount = violationCount;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public String getBatchId() {
        return batchId;
    }

    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    public List<ViolationRecord> getViolations() {
        return violations;
    }

    public void setViolations(List<ViolationRecord> violations) {
        this.violations = violations;
    }
}
