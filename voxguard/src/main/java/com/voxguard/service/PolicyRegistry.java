package com.voxguard.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.exception.InvalidPolicyException;
import com.voxguard.util.RegexSafetyValidator;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Loads, validates, and compiles configurable policy rules from JSON.
 */
@Component
public class PolicyRegistry {

    private static final Logger log = LoggerFactory.getLogger(PolicyRegistry.class);

    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final String policiesLocation;

    private volatile List<CompiledPolicyRule> rules = List.of();

    public PolicyRegistry(
        ObjectMapper objectMapper,
        ResourceLoader resourceLoader,
        @Value("${voxguard.policies.location:classpath:policies.json}") String policiesLocation
    ) {
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.policiesLocation = policiesLocation;
    }

    @PostConstruct
    public void loadOnStartup() {
        Resource resource = resourceLoader.getResource(policiesLocation);
        if (!resource.exists()) {
            throw new IllegalStateException("Policies configuration file not found: " + policiesLocation);
        }
        try (InputStream is = resource.getInputStream()) {
            List<PolicyRuleDefinition> definitions = objectMapper.readValue(
                is,
                new TypeReference<List<PolicyRuleDefinition>>() {}
            );
            this.rules = compileRules(definitions);
            long activeCount = this.rules.stream().filter(CompiledPolicyRule::isActive).count();
            long invalidCount = this.rules.stream().filter(r -> !r.valid()).count();
            log.info(
                "Loaded {} policy rules ({} active, {} invalid) from {}",
                this.rules.size(),
                activeCount,
                invalidCount,
                policiesLocation
            );
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load policies from " + policiesLocation, ex);
        }
    }

    public List<CompiledPolicyRule> getAllRules() {
        return rules;
    }

    public List<CompiledPolicyRule> getActiveRules() {
        return rules.stream().filter(CompiledPolicyRule::isActive).toList();
    }

    /**
     * Compiles a list of rule definitions safely. Invalid patterns are captured on the
     * resulting CompiledPolicyRule without crashing valid rules.
     */
    public static List<CompiledPolicyRule> compileRules(List<PolicyRuleDefinition> definitions) {
        if (definitions == null) {
            return List.of();
        }
        List<CompiledPolicyRule> compiled = new ArrayList<>(definitions.size());
        for (PolicyRuleDefinition def : definitions) {
            compiled.add(compileSingleRule(def));
        }
        return Collections.unmodifiableList(compiled);
    }

    public static CompiledPolicyRule compileSingleRule(PolicyRuleDefinition def) {
        if (def == null) {
            throw new InvalidPolicyException("Policy rule definition must not be null");
        }
        if (def.ruleId() == null || def.ruleId().isBlank()) {
            return new CompiledPolicyRule(def, null, false, "ruleId must not be blank");
        }
        if (def.severity() == null) {
            return new CompiledPolicyRule(def, null, false, "severity must not be null");
        }

        String effectivePattern = buildEffectivePattern(def);
        if (effectivePattern == null || effectivePattern.isBlank()) {
            return new CompiledPolicyRule(
                def,
                null,
                false,
                "Rule must specify a non-blank pattern or non-empty keywords list"
            );
        }

        try {
            Pattern pattern = RegexSafetyValidator.compileSafely(effectivePattern);
            return new CompiledPolicyRule(def, pattern, true, null);
        } catch (InvalidPolicyException ex) {
            log.warn("Invalid policy rule {} ({}): {}", def.ruleId(), def.name(), ex.getMessage());
            return new CompiledPolicyRule(def, null, false, ex.getMessage());
        }
    }

    private static String buildEffectivePattern(PolicyRuleDefinition def) {
        boolean hasPattern = def.pattern() != null && !def.pattern().isBlank();
        List<String> keywords = def.keywords() == null
            ? List.of()
            : def.keywords().stream()
                .filter(k -> k != null && !k.isBlank())
                .map(String::trim)
                .toList();

        if (hasPattern && keywords.isEmpty()) {
            return def.pattern();
        }
        if (!hasPattern && !keywords.isEmpty()) {
            return keywords.stream()
                .map(Pattern::quote)
                .collect(Collectors.joining("|", "\\b(?:", ")\\b"));
        }
        if (hasPattern) {
            String keywordRegex = keywords.stream()
                .map(Pattern::quote)
                .collect(Collectors.joining("|", "\\b(?:", ")\\b"));
            return "(?:" + def.pattern() + ")|(?:" + keywordRegex + ")";
        }
        return null;
    }
}
