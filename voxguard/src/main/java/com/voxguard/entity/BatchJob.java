package com.voxguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Tracks batch ingestion, synthetic demo generation, and benchmark execution runs.
 */
@Entity
@Table(
    name = "batch_jobs",
    indexes = {
        @Index(name = "idx_batch_jobs_created_at", columnList = "created_at")
    }
)
public class BatchJob {

    @Id
    @Column(name = "batch_id", nullable = false, length = 64)
    private String batchId;

    @Column(name = "source", nullable = false, length = 40)
    private String source;

    @Column(name = "total_requested", nullable = false)
    private int totalRequested;

    @Column(name = "accepted_count", nullable = false)
    private int acceptedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    @Column(name = "compliant_count", nullable = false)
    private int compliantCount;

    @Column(name = "non_compliant_count", nullable = false)
    private int nonCompliantCount;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "notes", length = 1000)
    private String notes;

    public String getBatchId() {
        return batchId;
    }

    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public int getTotalRequested() {
        return totalRequested;
    }

    public void setTotalRequested(int totalRequested) {
        this.totalRequested = totalRequested;
    }

    public int getAcceptedCount() {
        return acceptedCount;
    }

    public void setAcceptedCount(int acceptedCount) {
        this.acceptedCount = acceptedCount;
    }

    public int getDuplicateCount() {
        return duplicateCount;
    }

    public void setDuplicateCount(int duplicateCount) {
        this.duplicateCount = duplicateCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public int getCompliantCount() {
        return compliantCount;
    }

    public void setCompliantCount(int compliantCount) {
        this.compliantCount = compliantCount;
    }

    public int getNonCompliantCount() {
        return nonCompliantCount;
    }

    public void setNonCompliantCount(int nonCompliantCount) {
        this.nonCompliantCount = nonCompliantCount;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
