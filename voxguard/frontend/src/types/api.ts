export type CallStatus = 'COMPLIANT' | 'NON_COMPLIANT';

export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface ViolationResponse {
  id: number | null;
  ruleId: string;
  ruleName: string;
  description: string;
  severity: Severity;
  category: string | null;
  remediation: string | null;
  evidenceSnippet: string;
  matchStart: number;
  matchEnd: number;
  riskContribution: number;
  detectedAt: string;
}

export interface CallSummaryResponse {
  callId: string;
  timestamp: string;
  customerId: string;
  status: CallStatus;
  riskScore: number;
  highestSeverity: Severity | null;
  violationCount: number;
  processedAt: string;
  batchId: string | null;
}

export interface CallDetailResponse extends CallSummaryResponse {
  transcriptText: string;
  duplicate: boolean;
  violations: ViolationResponse[];
}

export interface PagedCallsResponse {
  content: CallSummaryResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface RuleViolationCount {
  ruleId: string;
  ruleName: string;
  severity: Severity;
  count: number;
}

export interface StatsResponse {
  totalUniqueCalls: number;
  compliantCalls: number;
  nonCompliantCalls: number;
  totalViolations: number;
  complianceRate: number;
  hasData: boolean;
  averageRiskScore: number;
  violationsBySeverity: Record<Severity, number>;
  callsByHighestSeverity: Record<Severity, number>;
  topViolatedRules: RuleViolationCount[];
}

export interface PolicyRuleResponse {
  ruleId: string;
  name: string;
  description: string;
  pattern: string | null;
  keywords: string[];
  severity: Severity;
  enabled: boolean;
  valid: boolean;
  validationError: string | null;
  category: string | null;
  remediation: string | null;
}

export interface PoliciesResponse {
  totalConfigured: number;
  activeRules: number;
  invalidRules: number;
  rules: PolicyRuleResponse[];
}

export interface HealthResponse {
  status: string;
  service: string;
  timestamp: string;
  activePolicies: number;
  totalCallsStored: number;
}

export interface TranscriptSubmissionRequest {
  callId: string;
  timestamp: string;
  customerId: string;
  text: string;
}

export interface BatchItemError {
  index: number;
  callId: string | null;
  reason: string;
}

export interface BatchProcessResponse {
  batchId: string;
  source: string;
  totalRequested: number;
  acceptedCount: number;
  duplicateCount: number;
  failedCount: number;
  compliantCount: number;
  nonCompliantCount: number;
  durationMs: number;
  callsPerSecond: number;
  errors: BatchItemError[];
}

export interface ApiErrorResponse {
  timestamp?: string;
  status: number;
  error?: string;
  message: string;
  path?: string;
  details?: string[];
}
