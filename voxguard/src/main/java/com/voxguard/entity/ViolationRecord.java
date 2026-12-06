package com.voxguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Audit log record representing one matched policy rule occurrence within a call transcript.
 */
@Entity
@Table(
    name = "violation_records",
    indexes = {
        @Index(name = "idx_violation_call_record", columnList = "call_record_id"),
        @Index(name = "idx_violation_severity", columnList = "severity"),
        @Index(name = "idx_violation_rule_id", columnList = "rule_id"),
        @Index(name = "idx_violation_detected_at", columnList = "detected_at")
    }
)
public class ViolationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "violation_record_seq")
    @SequenceGenerator(name = "violation_record_seq", sequenceName = "violation_record_seq", allocationSize = 500)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "call_record_id", nullable = false)
    private CallRecord callRecord;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "rule_name", nullable = false, length = 160)
    private String ruleName;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private Severity severity;

    @Column(name = "category", length = 80)
    private String category;

    @Column(name = "remediation", length = 500)
    private String remediation;

    @Column(name = "evidence_snippet", nullable = false, length = 300)
    private String evidenceSnippet;

    @Column(name = "match_start", nullable = false)
    private int matchStart;

    @Column(name = "match_end", nullable = false)
    private int matchEnd;

    @Column(name = "risk_contribution", nullable = false)
    private int riskContribution;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    public Long getId() {
        return id;
    }

    public CallRecord getCallRecord() {
        return callRecord;
    }

    public void setCallRecord(CallRecord callRecord) {
        this.callRecord = callRecord;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String ruleName) {
        this.ruleName = ruleName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getRemediation() {
        return remediation;
    }

    public void setRemediation(String remediation) {
        this.remediation = remediation;
    }

    public String getEvidenceSnippet() {
        return evidenceSnippet;
    }

    public void setEvidenceSnippet(String evidenceSnippet) {
        this.evidenceSnippet = evidenceSnippet;
    }

    public int getMatchStart() {
        return matchStart;
    }

    public void setMatchStart(int matchStart) {
        this.matchStart = matchStart;
    }

    public int getMatchEnd() {
        return matchEnd;
    }

    public void setMatchEnd(int matchEnd) {
        this.matchEnd = matchEnd;
    }

    public int getRiskContribution() {
        return riskContribution;
    }

    public void setRiskContribution(int riskContribution) {
        this.riskContribution = riskContribution;
    }

    public LocalDateTime getDetectedAt() {
        return detectedAt;
    }

    public void setDetectedAt(LocalDateTime detectedAt) {
        this.detectedAt = detectedAt;
    }
}
