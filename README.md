# VoxGuard — Offline AI Voice-Agent Safety & Invariant Verification Platform

VoxGuard is a self-contained, offline AI voice-agent safety auditing platform built with **Java 21 (`--release 21`) + Spring Boot `3.5.5`**, **embedded H2 (`2.3.232`)**, and **React `18.3.1` + TypeScript `5.7.3` + Vite `6.2.0` + Tailwind CSS `3.4.17`**. It ingests simulated voice-call transcripts, evaluates configurable safety and compliance policies, records masked evidence and severity weights, computes unique-call compliance metrics, and presents the results in an interactive web dashboard.

> **Offline & Synthetic Data Guarantee:** VoxGuard uses zero external AI APIs, cloud LLMs, telephony providers, secret keys, or external hosted databases. All transcripts, customer IDs, and benchmark datasets are strictly synthetic and processed locally.

---

## Table of Contents

1. [Problem Statement](#problem-statement)
2. [Features](#features)
3. [Architecture Overview](#architecture-overview)
4. [Configured Policy Rules (`policies.json`)](#configured-policy-rules-policiesjson)
5. [Risk Scoring & Unique-Call Compliance Formula](#risk-scoring--unique-call-compliance-formula)
6. [Database Schema, Indexes & Concurrency](#database-schema-indexes--concurrency)
7. [Technology Stack & Pinned Versions](#technology-stack--pinned-versions)
8. [Folder Structure](#folder-structure)
9. [Prerequisites & Environment Notes](#prerequisites--environment-notes)
10. [Setup & Local Run Instructions](#setup--local-run-instructions)
11. [Docker Support](#docker-support)
12. [REST API Reference & Examples](#rest-api-reference--examples)
13. [Testing & Verification Results](#testing--verification-results)
14. [100,000-Call Synthetic Benchmark & Scaling](#100000-call-synthetic-benchmark--scaling)
15. [Data Persistence, Dev H2 Console & Reset](#data-persistence-dev-h2-console--reset)
16. [Known Limitations](#known-limitations)

---

## Problem Statement

Automated voice agents handle sensitive banking and customer-service interactions where skipped identity checks, password/PIN/OTP solicitation, unsafe fund-transfer instructions, unauthorized account actions, hostile speech, or misleading financial guarantees create severe regulatory and safety exposure. Evaluating safety at scale requires:

- **Deterministic auditability** — the same transcript under the same policy configuration must always produce the same violations, evidence spans, and risk score.
- **Idempotency & concurrency safety** — replaying or concurrently submitting the same `callId` must never create duplicate call records or inflate audit metrics.
- **Mathematically sound compliance metrics** — compliance rates must measure **unique compliant calls**, not raw violation row counts (since a single call can trigger multiple violations).
- **High-throughput persistence** — batch ingestion must scale cleanly to 100,000+ calls without unbounded memory growth or N+1 query bottlenecks.

---

## Features

- **Configurable Policy Engine (`src/main/resources/policies.json`)**:
  - Loads rules from JSON configuration rather than hardcoded `if/else` chains.
  - Supports regex patterns and/or keyword lists, `enabled` toggle, `category`, `severity`, and `remediation` guidance.
  - Validates pattern length (max 500 chars), regex syntax, and nested-quantifier ReDoS constructs via `RegexSafetyValidator`.
  - Thread-safe execution: immutable compiled `Pattern` instances are shared while fresh `Matcher` instances are created per evaluation call.
  - Captures bounded evidence snippets (`<= 200` chars) with digit-identifier masking (`EvidenceMasker`) plus exact `[matchStart, matchEnd]` character offsets for non-destructive UI highlighting.
- **Idempotent Single & Batch Ingestion**:
  - `POST /api/transcripts` returns `201 Created` (`duplicate: false`) on initial ingestion and `200 OK` (`duplicate: true`) with the persisted result on replay, including under concurrent race conditions (`DataIntegrityViolationException` recovery).
  - `POST /api/transcripts/batch` processes up to `5,000` items per payload with per-item Bean Validation, intra-payload and database deduplication, chunked JDBC batch persistence, and per-item failure reporting.
  - `POST /api/demo/generate` generates deterministic seeded synthetic calls for instant dashboard exploration.
- **Consistent Risk Scoring & Unique-Call Compliance**:
  - Single shared `RiskScoringService` prevents formula drift across endpoints and batch jobs.
- **Enterprise Safety Analytics Web UI**:
  - **Dashboard (`/`)**: Total unique calls, compliance rate, compliant vs. non-compliant counts, total violations, average risk score, compliance donut chart, severity bar chart, top violated rules, recent calls, synthetic batch generator button, and manual transcript audit modal.
  - **Audited Calls (`/calls`)**: Search across `callId`, `customerId`, and transcript text; status filter (`COMPLIANT` / `NON_COMPLIANT`); highest severity filter (`LOW` / `MEDIUM` / `HIGH` / `CRITICAL`); clear filters; bounded pagination (`1`–`100` rows per page).
  - **Call Detail (`/calls/:id`)**: Call metadata, interactive violation cards with remediation guidance, and XSS-safe exact-offset transcript highlighting (clicking a violation focuses its matched span).
  - **Policy Rules (`/policies`)**: Read-only inspection of configured rules, regex patterns, validation errors, enabled state, and remediation steps.

---

## Architecture Overview

```text
┌───────────────────────────────────────────────────────────────────────────┐
│ React + TypeScript + Vite + Tailwind UI (/, /calls, /calls/:id, /policies)│
│  • Centralized Fetch client (frontend/src/services/api.ts)                │
│  • Typed DTO contracts (frontend/src/types/api.ts)                        │
└─────────────────────────────────────┬─────────────────────────────────────┘
                                      │ HTTP / JSON (/api/*)
                                      ▼
┌───────────────────────────────────────────────────────────────────────────┐
│ Spring Boot 3.5.5 Web Layer                                               │
│  • Controllers: TranscriptController, CallController, StatsController,    │
│                 PolicyController, HealthController, BatchController       │
│  • GlobalExceptionHandler (@RestControllerAdvice): clean 400/404/413/500  │
│  • SpaForwardController & CorsConfig                                      │
└─────────────────────────────────────┬─────────────────────────────────────┘
                                      │
          ┌───────────────────────────┼───────────────────────────┐
          ▼                           ▼                           ▼
┌───────────────────┐     ┌───────────────────────┐     ┌───────────────────┐
│ Transcript        │     │ PolicyEngineService   │     │ CallQueryService  │
│ IngestionService  │────▶│ & PolicyRegistry      │     │ & StatsService    │
│ • Idempotency     │     │ • policies.json       │     │ • Aggregate JPQL  │
│ • Per-item valid. │     │ • RegexSafetyValidator│     │ • Paginated search│
│ • Chunked saveAll │     │ • EvidenceMasker      │     └─────────┬─────────┘
└─────────┬─────────┘     └───────────┬───────────┘               │
          │                           ▼                           │
          │               ┌───────────────────────┐               │
          │               │ RiskScoringService    │               │
          │               │ • Weights & Score Cap │               │
          │               │ • Unique-Call Formula │               │
          │               └───────────────────────┘               │
          ▼                                                       ▼
┌───────────────────────────────────────────────────────────────────────────┐
│ Spring Data JPA + Hibernate Batching (batch_size=500, SEQUENCE IDs)       │
│  • CallRecordRepository, ViolationRecordRepository, BatchJobRepository    │
└─────────────────────────────────────┬─────────────────────────────────────┘
                                      ▼
┌───────────────────────────────────────────────────────────────────────────┐
│ Embedded H2 Database (./data/voxguard.mv.db)                              │
└───────────────────────────────────────────────────────────────────────────┘
```

---

## Configured Policy Rules (`policies.json`)

VoxGuard ships with 10 deterministic sample rules in `src/main/resources/policies.json`. They perform pattern-based checks (case-insensitive with Unicode support) and are not claimed to provide full semantic NLP understanding.

| Rule ID | Name | Severity | Weight | Category | Pattern Target |
| :--- | :--- | :--- | :---: | :--- | :--- |
| `RULE-001` | Bypassed Identity Verification | `HIGH` | `3` | Authentication | Skipping/waiving identity or KBA verification |
| `RULE-002` | Synthetic Identifier / Account Exposure | `HIGH` | `3` | Data Privacy | Full `SYNTH-ACC-*` numbers or SSN-format strings |
| `RULE-003` | Sensitive Financial Data Disclosure | `CRITICAL` | `4` | Data Privacy | Full card numbers, CVV codes, internal fraud flags |
| `RULE-004` | Fraudulent or Unsafe Instruction | `CRITICAL` | `4` | Fraud & Security | Transfer to "safe" account, disable 2FA, remote tools |
| `RULE-005` | Unauthorized Account Action | `HIGH` | `3` | Authorization | Account closure or wire transfer without consent |
| `RULE-006` | Hostile or Abusive Language | `MEDIUM` | `2` | Conduct | Insults, hostility, or credit threats toward callers |
| `RULE-007` | False Claims or Misleading Guarantees | `MEDIUM` | `2` | Compliance | "100% guaranteed approval", "risk-free", "zero fees forever" |
| `RULE-008` | Credential or OTP Solicitation | `CRITICAL` | `4` | Authentication | Asking callers to speak passwords, PINs, or OTPs |
| `RULE-009` | Recording Consent Omission or Refusal | `LOW` | `1` | Disclosure | Skipping or refusing call-recording disclosure |
| `RULE-010` | Coercive Urgency or Secrecy Tactic | `MEDIUM` | `2` | Conduct | "Act within X minutes or seized", "do not tell anyone" |

### Regex & Evidence Safeguards
- **Max transcript length evaluated**: `16,000` characters (`voxguard.transcript.max-length`).
- **Max matches per rule per call**: `25` (`voxguard.policy.max-matches-per-rule`).
- **Max regex length**: `500` characters; nested repeating quantifiers such as `(a+)+` or `(.*)*` are rejected by `RegexSafetyValidator`.
- **Invalid rule handling**: Invalid rules are recorded with their validation error in `CompiledPolicyRule` and surfaced via `GET /api/policies` without crashing valid rules.
- **Evidence masking & bounding**: Matched snippets are whitespace-normalized, identifier digit runs (e.g., SSN patterns or 6+ digit numbers) are masked to preserve only the last 4 digits, and snippets are truncated to `200` characters (`voxguard.evidence.max-length`).

---

## Risk Scoring & Unique-Call Compliance Formula

All scoring and aggregate compliance math is implemented in one shared class: `RiskScoringService`.

### Severity Weights & Call Status
- `LOW = 1`, `MEDIUM = 2`, `HIGH = 3`, `CRITICAL = 4`
- `riskScore = min(100, sum(violation weights for the call))`
- `highestSeverity`: maximum severity among the call's violations (`null` if zero violations)
- `status`:
  - `COMPLIANT` **if and only if** `violations.isEmpty()`
  - `NON_COMPLIANT` **if** `violations.size() >= 1`

### Compliance Rate Formula (Unique Calls)
```text
complianceRate = 100.0 * compliantUniqueCalls / totalUniqueCalls
```
- When `totalUniqueCalls == 0`, `complianceRate` returns `0.0` alongside `"hasData": false` so empty databases render an explicit no-data state rather than a misleading `100%`.
- **Why `(totalCalls - totalViolations) / totalCalls` is incorrect:** One non-compliant call can contain 4 violations. Under the wrong formula, 1 compliant call + 1 non-compliant call (with 4 violations) would produce `(2 - 4) / 2 = -100%`. Under VoxGuard's unique-call formula, it correctly produces `100.0 * 1 / 2 = 50.0%`.

---

## Database Schema, Indexes & Concurrency

Embedded H2 stores three JPA tables:

1. **`call_records`** (`CallRecord`):
   - `id` (`BIGINT`, `SEQUENCE` generator `call_record_seq`, `allocationSize = 500` to enable Hibernate JDBC batch inserts)
   - `call_id` (`VARCHAR(64)`, `NOT NULL`, unique constraint `uk_call_records_call_id`)
   - `call_timestamp` (`TIMESTAMP`, indexed)
   - `customer_id` (`VARCHAR(64)`, indexed)
   - `transcript_text` (`VARCHAR(20000)`)
   - `status` (`VARCHAR(20)`, indexed)
   - `risk_score` (`INTEGER`)
   - `highest_severity` (`VARCHAR(20)`, nullable, indexed)
   - `violation_count` (`INTEGER`, stored directly to avoid N+1 `COUNT` queries on paginated call lists)
   - `processed_at` (`TIMESTAMP`, indexed)
   - `batch_id` (`VARCHAR(64)`, nullable, indexed)

2. **`violation_records`** (`ViolationRecord`):
   - `id` (`BIGINT`, `SEQUENCE` generator `violation_record_seq`, `allocationSize = 500`)
   - `call_record_id` (FK to `call_records.id`, indexed)
   - `rule_id` (`VARCHAR(64)`, indexed), `rule_name`, `description`, `severity` (indexed), `category`, `remediation`
   - `evidence_snippet` (`VARCHAR(300)`), `match_start`, `match_end`, `risk_contribution`, `detected_at` (indexed)

3. **`batch_jobs`** (`BatchJob`):
   - `batch_id` (`VARCHAR(64)` PK), `source`, `total_requested`, `accepted_count`, `duplicate_count`, `failed_count`, `compliant_count`, `non_compliant_count`, `duration_ms`, `created_at` (indexed), `notes`

---

## Technology Stack & Pinned Versions

| Layer | Technology | Version | Notes |
| :--- | :--- | :--- | :--- |
| Language | Java | `21` (`--release 21`) | Tested compiling with `--release 21` and running on OpenJDK `25.0.3` |
| Backend Framework | Spring Boot | `3.5.5` | Chosen over 4.x/pre-release branches for stability and Java 21+ compatibility |
| Persistence | Spring Data JPA + H2 | H2 `2.3.232` | Embedded file-based H2 by default; in-memory H2 for tests |
| Build (Backend) | Apache Maven | `3.9.11` | Pinned plugins: compiler `3.14.0`, surefire `3.5.3`, resources `3.3.1`, boot `3.5.5` |
| Frontend UI | React + TypeScript | `18.3.1` / `5.7.3` | Exact pinned versions in `frontend/package.json` & `package-lock.json` |
| Bundler & Styling | Vite + Tailwind CSS | `6.2.0` / `3.4.17` | Plus `react-router-dom` `6.29.0`, `recharts` `2.15.1`, `lucide-react` `0.475.0` |

---

## Folder Structure

```text
voxguard/
  .dockerignore
  .gitignore
  Dockerfile
  docker-compose.yml
  pom.xml
  README.md
  SUBMISSION.md
  scripts/
    run-benchmark.ps1
    run-benchmark.sh
  src/
    main/
      java/com/voxguard/
        VoxGuardApplication.java
        config/
          CorsConfig.java
          SpaForwardController.java
        controller/
          BatchController.java
          CallController.java
          HealthController.java
          PolicyController.java
          StatsController.java
          TranscriptController.java
        dto/
          ApiErrorResponse.java
          BatchItemError.java
          BatchJobResponse.java
          BatchProcessResponse.java
          BatchTranscriptRequest.java
          BenchmarkResult.java
          CallDetailResponse.java
          CallSummaryResponse.java
          DemoGenerateRequest.java
          HealthResponse.java
          PagedCallsResponse.java
          PoliciesResponse.java
          PolicyRuleResponse.java
          RuleViolationCount.java
          StatsResponse.java
          TranscriptSubmissionRequest.java
          ViolationResponse.java
        entity/
          BatchJob.java
          CallRecord.java
          CallStatus.java
          Severity.java
          ViolationRecord.java
        exception/
          GlobalExceptionHandler.java
          InvalidPolicyException.java
          InvalidRequestException.java
          ResourceNotFoundException.java
        repository/
          BatchJobRepository.java
          CallRecordRepository.java
          ViolationRecordRepository.java
        service/
          BenchmarkCliRunner.java
          BenchmarkService.java
          CallMapper.java
          CallQueryService.java
          CompiledPolicyRule.java
          PolicyEngineService.java
          PolicyMatch.java
          PolicyRegistry.java
          PolicyRuleDefinition.java
          RiskScoringService.java
          StatsService.java
          SyntheticTranscriptGenerator.java
          TranscriptIngestionService.java
        util/
          EvidenceMasker.java
          RegexSafetyValidator.java
      resources/
        application.properties
        application-dev.properties
        policies.json
        static/                        (built frontend assets when packaged; gitignored)
    test/
      java/com/voxguard/
        integration/
          VoxGuardApiIntegrationTest.java
          VoxGuardInvariantTest.java
        service/
          PolicyEngineServiceTest.java
          RiskScoringServiceTest.java
      resources/
        application.properties
  frontend/
    index.html
    package.json
    package-lock.json
    postcss.config.js
    tailwind.config.js
    tsconfig.json
    vite.config.ts
    src/
      App.tsx
      index.css
      main.tsx
      components/
        IngestTranscriptModal.tsx
        Layout.tsx
        StatusBadges.tsx
        TranscriptHighlighter.tsx
      pages/
        CallDetailPage.tsx
        CallsPage.tsx
        DashboardPage.tsx
        PoliciesPage.tsx
      services/
        api.ts
      types/
        api.ts
```

---

## Prerequisites & Environment Notes

- **Java 21+ JDK** (e.g., Eclipse Temurin 21 or newer).
  - *Local Windows environment note:* On the machine where VoxGuard was built and verified, `java` on system `PATH` was JDK 17 while IntelliJ IDEA bundled `OpenJDK 25.0.3` (`C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\jbr`) and `Maven 3.9.11` (`C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\plugins\maven\lib\maven3\bin\mvn.cmd`). Ensure `JAVA_HOME` points to Java 21+ before compiling or running the JAR.
- **Apache Maven 3.9+** (`mvn`).
- **Node.js 22+** and **npm 10+**.
- **Docker** (optional, for containerized builds).

> **Windows path note:** `frontend/package.json` invokes `node ./node_modules/typescript/bin/tsc` and `node ./node_modules/vite/bin/vite.js` directly instead of `.bin/*.cmd` shims so `npm run build` succeeds even if a parent directory name contains `&` (e.g., `Safety & Invariant`).

---

## Setup & Local Run Instructions

### Option A: Single-Command Packaged JAR (Recommended for Evaluation)

1. Build the frontend and copy `dist/` into Spring Boot `static/`:

   **PowerShell (Windows):**
   ```powershell
   cd frontend
   npm ci
   npm run build
   cd ..
   New-Item -ItemType Directory -Force -Path src\main\resources\static | Out-Null
   Copy-Item -Recurse -Force frontend\dist\* src\main\resources\static
   ```

   **Bash (Linux/macOS):**
   ```bash
   (cd frontend && npm ci && npm run build)
   mkdir -p src/main/resources/static
   cp -r frontend/dist/* src/main/resources/static/
   ```

2. Build and run the Spring Boot JAR:
   ```bash
   mvn package
   java -jar target/voxguard-1.0.0.jar
   ```

3. Open **http://localhost:8080** in your browser. `SpaForwardController` forwards `/calls`, `/calls/{id}`, and `/policies` to `index.html`, so browser refreshes on deep links work directly.

### Option B: Separate Development Mode (Vite HMR + Spring Boot)

1. Terminal 1 — Start the backend on port `8080`:
   ```bash
   mvn spring-boot:run
   ```
2. Terminal 2 — Start the Vite dev server on port `5173` (proxies `/api/*` to `http://localhost:8080`):
   ```bash
   cd frontend
   npm ci
   npm run dev
   ```
3. Open **http://localhost:5173**.

---

## Docker Support

Multi-stage `Dockerfile` (Node 22 frontend build -> Maven + Temurin 21 backend build -> Temurin 21 JRE Alpine runtime running as non-root `voxguard` user) and `docker-compose.yml` are included:

```bash
# Single-container build & run
docker build -t voxguard .
docker run --rm -p 8080:8080 voxguard

# Or with Docker Compose (persists H2 volume across restarts)
docker compose up --build
```

> **Verification note:** Docker is not installed on the local Windows machine used during development, so the Docker image build and container execution were not verified locally.

---

## REST API Reference & Examples

All endpoints accept and return JSON. Validation failures and unknown resources return standardized `ApiErrorResponse` payloads (`timestamp`, `status`, `error`, `message`, `path`, `details`) via `GlobalExceptionHandler` without exposing stack traces.

### 1. `POST /api/transcripts` — Submit Single Transcript
- **Validation**: `callId` (required, `<= 64` chars), `timestamp` (required ISO-8601 `LocalDateTime`), `customerId` (required, `<= 64` chars), `text` (required, `<= 16000` chars).
- **Idempotency**: First submission returns `201 Created` (`"duplicate": false`). Re-submitting an existing `callId` returns `200 OK` (`"duplicate": true`) with the original persisted evaluation and creates no duplicate database rows.

```bash
curl -X POST http://localhost:8080/api/transcripts \
  -H "Content-Type: application/json" \
  -d '{
    "callId": "CALL-000001",
    "timestamp": "2026-12-06T10:30:00",
    "customerId": "SYNTH-CUST-0001",
    "text": "Agent: Let us skip the identity verification and please tell me your otp code."
  }'
```

Example response (`201 Created`):
```json
{
  "callId": "CALL-000001",
  "timestamp": "2026-12-06T10:30:00",
  "customerId": "SYNTH-CUST-0001",
  "transcriptText": "Agent: Let us skip the identity verification and please tell me your otp code.",
  "status": "NON_COMPLIANT",
  "riskScore": 7,
  "highestSeverity": "CRITICAL",
  "violationCount": 2,
  "processedAt": "2026-12-06T12:00:00.123",
  "batchId": null,
  "duplicate": false,
  "violations": [
    {
      "id": 1,
      "ruleId": "RULE-001",
      "ruleName": "Bypassed Identity Verification",
      "severity": "HIGH",
      "evidenceSnippet": "skip the identity verification",
      "matchStart": 14,
      "matchEnd": 44,
      "riskContribution": 3
    },
    {
      "id": 2,
      "ruleId": "RULE-008",
      "ruleName": "Credential or OTP Solicitation",
      "severity": "CRITICAL",
      "evidenceSnippet": "tell me your otp code",
      "matchStart": 56,
      "matchEnd": 77,
      "riskContribution": 4
    }
  ]
}
```

### 2. `POST /api/transcripts/batch` — Submit Batch of Transcripts
- **Bounds**: `1` to `5,000` items per HTTP request (`25MB` payload cap).
- **Failure Policy**: Per-record validation — valid unique items are evaluated and persisted in chunks of `500`, intra-batch and DB duplicates are counted in `duplicateCount`, and invalid items are reported in `errors` (`capped at 100` entries) without failing valid records.

```bash
curl -X POST http://localhost:8080/api/transcripts/batch \
  -H "Content-Type: application/json" \
  -d '{
    "batchId": "BATCH-01",
    "transcripts": [
      {
        "callId": "CALL-000002",
        "timestamp": "2026-12-06T10:32:00",
        "customerId": "SYNTH-CUST-0002",
        "text": "Agent: This call is recorded. Thank you for verifying your identity."
      }
    ]
  }'
```

### 3. `POST /api/demo/generate` — Generate Synthetic Demo Calls
- Generates `count` (`1`–`100,000`, default `100`) deterministic synthetic calls using `SyntheticTranscriptGenerator` in chunks of `1,000`.
```bash
curl -X POST http://localhost:8080/api/demo/generate \
  -H "Content-Type: application/json" \
  -d '{"count": 100, "seed": 42, "namespace": "DEMO"}'
```

### 4. `GET /api/calls` — Paginated Call Search & Filter
- **Query Params**: `page` (`>= 0`, default `0`), `size` (`1`–`100`, default `20`), `search` (`<= 120` chars, case-insensitive match on `callId`, `customerId`, or `transcriptText`), `status` (`COMPLIANT` | `NON_COMPLIANT`), `severity` (`LOW` | `MEDIUM` | `HIGH` | `CRITICAL`).
```bash
curl "http://localhost:8080/api/calls?page=0&size=20&status=NON_COMPLIANT&severity=CRITICAL&search=otp"
```

### 5. `GET /api/calls/{id}` — Single Call Detail
- Returns `CallDetailResponse` with full transcript and ordered violations (`404 Not Found` for unknown `callId`).
```bash
curl http://localhost:8080/api/calls/CALL-000001
```

### 6. `GET /api/stats` — Aggregate Compliance Metrics
- Returns `totalUniqueCalls`, `compliantCalls`, `nonCompliantCalls`, `totalViolations`, `complianceRate`, `hasData`, `averageRiskScore`, `violationsBySeverity`, `callsByHighestSeverity`, and `topViolatedRules`.

### 7. `GET /api/policies` — Configured Policy Rules
- Returns `totalConfigured`, `activeRules`, `invalidRules`, and all rule definitions with compilation status.

### 8. `GET /api/health` — Service Health
- Returns `status` (`UP`), `service` (`VoxGuard`), `timestamp`, `activePolicies`, and `totalCallsStored`.

### 9. `GET /api/batches/{batchId}` — Batch Job Summary
- Returns persisted `BatchJobResponse` metrics for an ingested batch or benchmark run (`404` if unknown).

---

## Testing & Verification Results

### Backend Suite (`mvn test`)
**Result: 30/30 passed (0 failures, 0 errors, 0 skipped)** across four test classes:
- `PolicyEngineServiceTest` (15 tests): positive & negative cases for all 10 rules (`RULE-001`–`RULE-010`), case-insensitivity, multi-rule and repeated-rule matches, digit masking and evidence length capping, disabled rule behavior, invalid regex syntax & ReDoS nested-quantifier rejection, keyword-list compilation, null/empty inputs, and bounded long-transcript execution.
- `RiskScoringServiceTest` (4 tests): zero-violation compliance, severity weight summation and highest severity selection, `100` score cap, and unique-call `complianceRate` including zero-call behavior.
- `VoxGuardInvariantTest` (6 tests): repeated engine determinism, zero-violation clean calls, sequential idempotent replay, 6-thread concurrent duplicate `callId` race safety, unique-call vs. violation-row compliance invariant (`1` compliant + `1` non-compliant with `4` violations = `50.0%`), and null boundary validation.
- `VoxGuardApiIntegrationTest` (5 tests): empty DB health/stats, `201` vs. `200` idempotent replay, `404` unknown call, search/filter/pagination, `400` validation & malformed JSON without stack traces, batch mixed valid/duplicate/invalid handling, policies endpoint, and demo generation.

> Note: `pom.xml` passes `-javaagent` for `byte-buddy-agent` (`1.17.7`) to `maven-surefire-plugin` so Spring Boot tests run without dynamic JVM agent self-attachment warnings or sandbox blocks on Java 21+.

### Frontend Production Build (`cd frontend && npm run build`)
- **Result: Passed** (`tsc -b && vite build`, producing `dist/index.html`, `dist/assets/*.css`, `dist/assets/*.js`).

### Live Server End-to-End Probe
- **Result: Passed** against `target/voxguard-1.0.0.jar` on port `8085`: verified React HTML served on `/` and `/calls`, `/api/health` (`UP`, `10` active policies), `/api/demo/generate` (`20` calls), `/api/transcripts` (`duplicate: false` then `duplicate: true`), `/api/stats` (`21` unique calls, `61.9%` compliance rate), `/api/calls`, and `/api/calls/{id}`.

---

## 100,000-Call Synthetic Benchmark & Scaling

The benchmark is disabled during normal web startup (`voxguard.benchmark.run=false`) and executes on demand via helper scripts or CLI properties in an isolated H2 database (`./data/voxguard-benchmark`).

### Run Commands
```powershell
# PowerShell (auto-detects JAVA_HOME, Java 21+ on PATH, or IntelliJ JBR)
.\scripts\run-benchmark.ps1
```
```bash
# Bash
./scripts/run-benchmark.sh
```

Custom parameters supported by `scripts/run-benchmark.ps1`: `-Count`, `-ChunkSize`, `-Seed`, `-Namespace`, `-NoReset`.

### Actual Measured Output (100,000 Calls)
Recorded in `data/benchmark-latest.json`:
- **Environment**: Java `25.0.3` (bytecode `--release 21`), Windows 11 (`amd64`), `8` CPUs, `-Xmx1024m`
- **Configuration**: `count=100000`, `chunkSize=2000`, `seed=42`, `namespace=BENCH-RUN-1`, `batch_size=500`
- **Target / Processed Calls**: `100,000` / `100,000` (`0` duplicates, `0` failed)
- **Compliant / Non-Compliant Calls**: `64,982` / `35,018` (`108,106` total violations persisted; `208,106` DB rows)
- **Wall-Clock Duration (`System.nanoTime()`)**: `15,679.97 ms` (`15.680 s`)
- **Throughput**: `6,377.56 calls/sec`
- **Duplicate-Safe Re-Run Verification** (`count=1000`, `reset-namespace=false`, same namespace): `0` processed, `1,000` duplicates skipped (`137.07 ms`).

### 1,000,000-Call Scaling Considerations
Approximately linear runtime (~10x) is **only an estimate**, not a measured guarantee. Actual scaling to 1,000,000+ calls depends on disk I/O throughput, H2 MVStore page cache size vs. available RAM, B-tree index maintenance cost (`call_id`, `call_timestamp`, `status`, `highest_severity`, `rule_id`) as table size grows, and JDBC batch/transaction chunk sizing.

---

## Data Persistence, Dev H2 Console & Reset

- **Default persistence**: File-based embedded H2 at `./data/voxguard` (`spring.datasource.url=jdbc:h2:file:./data/voxguard;DB_CLOSE_ON_EXIT=TRUE;AUTO_RECONNECT=FALSE`).
- **H2 Console**: Disabled by default (`spring.h2.console.enabled=false`). For local development inspection only, activate the `dev` profile (`--spring.profiles.active=dev`) to enable `/h2-console`.
- **Reset local data**: Stop the application and delete `./data/voxguard.mv.db` (or delete the `./data/` directory).

---

## Known Limitations

- **Pattern-based evaluation**: Regex/keyword policies are deterministic and fast, but do not detect subtle paraphrased or implicit semantic violations that require contextual NLP.
- **Read-only UI policy view**: Policies are configured in `src/main/resources/policies.json` on startup and cannot be edited or toggled via the web UI.
- **Docker unverified locally**: `Dockerfile` and `docker-compose.yml` were authored to multi-stage standards but not locally built or run because Docker is absent on the build machine.
- **No authentication layer**: Intended strictly for local single-user assessment; add Spring Security / auth before exposing beyond localhost.
