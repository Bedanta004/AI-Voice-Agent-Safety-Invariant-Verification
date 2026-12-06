package com.voxguard.controller;

import com.voxguard.dto.HealthResponse;
import com.voxguard.repository.CallRecordRepository;
import com.voxguard.service.PolicyRegistry;
import java.time.LocalDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final PolicyRegistry policyRegistry;
    private final CallRecordRepository callRecordRepository;

    public HealthController(PolicyRegistry policyRegistry, CallRecordRepository callRecordRepository) {
        this.policyRegistry = policyRegistry;
        this.callRecordRepository = callRecordRepository;
    }

    @GetMapping
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse(
            "UP",
            "VoxGuard",
            LocalDateTime.now(),
            policyRegistry.getActiveRules().size(),
            callRecordRepository.count()
        ));
    }
}
