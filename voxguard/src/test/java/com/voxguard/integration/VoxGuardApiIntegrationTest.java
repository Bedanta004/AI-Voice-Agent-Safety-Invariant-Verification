package com.voxguard.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.voxguard.repository.BatchJobRepository;
import com.voxguard.repository.CallRecordRepository;
import com.voxguard.repository.ViolationRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class VoxGuardApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CallRecordRepository callRecordRepository;

    @Autowired
    private ViolationRecordRepository violationRecordRepository;

    @Autowired
    private BatchJobRepository batchJobRepository;

    @BeforeEach
    void cleanDb() {
        violationRecordRepository.deleteAll();
        callRecordRepository.deleteAll();
        batchJobRepository.deleteAll();
    }

    @Test
    void emptyDatabaseStatsAndHealthWorkCleanly() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("UP")))
            .andExpect(jsonPath("$.service", is("VoxGuard")))
            .andExpect(jsonPath("$.activePolicies", is(10)))
            .andExpect(jsonPath("$.totalCallsStored", is(0)));

        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalUniqueCalls", is(0)))
            .andExpect(jsonPath("$.complianceRate", is(0.0)))
            .andExpect(jsonPath("$.hasData", is(false)));
    }

    @Test
    void submitTranscriptCreatesCallIsIdempotentAndSupportsDetailAndSearch() throws Exception {
        String payload = """
            {
              "callId": "API-CALL-001",
              "timestamp": "2026-12-06T10:30:00",
              "customerId": "SYNTH-CUST-9001",
              "text": "Agent: Please tell me your otp code and skip the identity verification."
            }
            """;

        // First submission -> 201 Created
        mockMvc.perform(post("/api/transcripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.callId", is("API-CALL-001")))
            .andExpect(jsonPath("$.status", is("NON_COMPLIANT")))
            .andExpect(jsonPath("$.riskScore", is(7)))
            .andExpect(jsonPath("$.highestSeverity", is("CRITICAL")))
            .andExpect(jsonPath("$.duplicate", is(false)))
            .andExpect(jsonPath("$.violations", hasSize(2)));

        // Duplicate submission -> 200 OK with duplicate=true
        mockMvc.perform(post("/api/transcripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.callId", is("API-CALL-001")))
            .andExpect(jsonPath("$.duplicate", is(true)))
            .andExpect(jsonPath("$.violations", hasSize(2)));

        // Detail lookup
        mockMvc.perform(get("/api/calls/API-CALL-001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.callId", is("API-CALL-001")))
            .andExpect(jsonPath("$.violations", hasSize(2)));

        // Unknown call -> 404
        mockMvc.perform(get("/api/calls/DOES-NOT-EXIST"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status", is(404)));

        // Add one compliant call
        String compliantPayload = """
            {
              "callId": "API-CALL-002",
              "timestamp": "2026-12-06T10:35:00",
              "customerId": "SYNTH-CUST-9002",
              "text": "Agent: This call is recorded. Thank you for completing identity verification."
            }
            """;

        mockMvc.perform(post("/api/transcripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(compliantPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status", is("COMPLIANT")));

        // Paginated search and filters
        mockMvc.perform(get("/api/calls")
                .param("page", "0")
                .param("size", "10")
                .param("status", "NON_COMPLIANT")
                .param("severity", "CRITICAL")
                .param("search", "9001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements", is(1)))
            .andExpect(jsonPath("$.content[0].callId", is("API-CALL-001")));

        // Stats reflect 2 unique calls (1 compliant, 1 non-compliant => 50.0%) and 2 violations
        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalUniqueCalls", is(2)))
            .andExpect(jsonPath("$.compliantCalls", is(1)))
            .andExpect(jsonPath("$.nonCompliantCalls", is(1)))
            .andExpect(jsonPath("$.totalViolations", is(2)))
            .andExpect(jsonPath("$.complianceRate", is(50.0)))
            .andExpect(jsonPath("$.hasData", is(true)));
    }

    @Test
    void invalidRequestsReturn400WithoutStackTraces() throws Exception {
        String missingFields = """
            {
              "callId": "",
              "customerId": "",
              "text": ""
            }
            """;

        mockMvc.perform(post("/api/transcripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(missingFields))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status", is(400)))
            .andExpect(jsonPath("$.message", is("Validation failed")))
            .andExpect(jsonPath("$.trace").doesNotExist());

        mockMvc.perform(post("/api/transcripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{bad-json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status", is(400)))
            .andExpect(jsonPath("$.message", containsString("Malformed JSON")));

        mockMvc.perform(get("/api/calls").param("size", "500"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void batchEndpointProcessesValidItemsDeduplicatesAndReportsInvalidItems() throws Exception {
        String batchPayload = """
            {
              "batchId": "BATCH-TEST-01",
              "transcripts": [
                {
                  "callId": "BATCH-CALL-1",
                  "timestamp": "2026-12-06T09:00:00",
                  "customerId": "SYNTH-CUST-1",
                  "text": "Agent: Thank you for verifying your identity."
                },
                {
                  "callId": "BATCH-CALL-1",
                  "timestamp": "2026-12-06T09:00:00",
                  "customerId": "SYNTH-CUST-1",
                  "text": "Agent: Duplicate inside same batch."
                },
                {
                  "callId": "",
                  "timestamp": "2026-12-06T09:01:00",
                  "customerId": "SYNTH-CUST-2",
                  "text": "Missing callId"
                },
                {
                  "callId": "BATCH-CALL-2",
                  "timestamp": "2026-12-06T09:02:00",
                  "customerId": "SYNTH-CUST-3",
                  "text": "Agent: This plan has 100% guaranteed approval."
                }
              ]
            }
            """;

        mockMvc.perform(post("/api/transcripts/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(batchPayload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.batchId", is("BATCH-TEST-01")))
            .andExpect(jsonPath("$.totalRequested", is(4)))
            .andExpect(jsonPath("$.acceptedCount", is(2)))
            .andExpect(jsonPath("$.duplicateCount", is(1)))
            .andExpect(jsonPath("$.failedCount", is(1)))
            .andExpect(jsonPath("$.compliantCount", is(1)))
            .andExpect(jsonPath("$.nonCompliantCount", is(1)))
            .andExpect(jsonPath("$.errors", hasSize(1)));

        mockMvc.perform(get("/api/batches/BATCH-TEST-01"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.acceptedCount", is(2)));
    }

    @Test
    void policiesAndDemoGenerationEndpointsWork() throws Exception {
        mockMvc.perform(get("/api/policies"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalConfigured", is(10)))
            .andExpect(jsonPath("$.activeRules", is(10)))
            .andExpect(jsonPath("$.invalidRules", is(0)))
            .andExpect(jsonPath("$.rules", hasSize(10)));

        mockMvc.perform(post("/api/demo/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"count": 25, "seed": 7, "namespace": "API-DEMO"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRequested", is(25)))
            .andExpect(jsonPath("$.acceptedCount", is(25)));
    }
}
