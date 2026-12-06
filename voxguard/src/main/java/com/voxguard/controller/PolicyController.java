package com.voxguard.controller;

import com.voxguard.dto.PoliciesResponse;
import com.voxguard.dto.PolicyRuleResponse;
import com.voxguard.service.CompiledPolicyRule;
import com.voxguard.service.PolicyRegistry;
import com.voxguard.service.PolicyRuleDefinition;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyRegistry policyRegistry;

    public PolicyController(PolicyRegistry policyRegistry) {
        this.policyRegistry = policyRegistry;
    }

    @GetMapping
    public ResponseEntity<PoliciesResponse> getPolicies() {
        List<CompiledPolicyRule> all = policyRegistry.getAllRules();
        List<PolicyRuleResponse> ruleDtos = all.stream()
            .map(compiled -> {
                PolicyRuleDefinition def = compiled.definition();
                return new PolicyRuleResponse(
                    def.ruleId(),
                    def.name(),
                    def.description(),
                    def.pattern(),
                    def.keywords() == null ? List.of() : def.keywords(),
                    def.severity(),
                    def.enabled(),
                    compiled.valid(),
                    compiled.validationError(),
                    def.category(),
                    def.remediation()
                );
            })
            .toList();

        int active = (int) all.stream().filter(CompiledPolicyRule::isActive).count();
        int invalid = (int) all.stream().filter(r -> !r.valid()).count();

        return ResponseEntity.ok(new PoliciesResponse(all.size(), active, invalid, ruleDtos));
    }
}
