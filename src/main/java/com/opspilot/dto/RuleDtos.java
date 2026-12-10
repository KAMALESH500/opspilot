package com.opspilot.dto;

import com.opspilot.enums.Criticality;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Severity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RuleDtos {
    private RuleDtos() { }

    public record RuleDto(Long id, String name, Severity minSeverity, Criticality minCriticality,
                          boolean customerImpactRequired, int minAffectedServices, Priority resultingPriority,
                          int ruleOrder, boolean active) { }

    public record RuleRequest(@NotBlank @Size(max = 150) String name,
                              Severity minSeverity,
                              Criticality minCriticality,
                              Boolean customerImpactRequired,
                              @Min(1) @Max(50) Integer minAffectedServices,
                              @NotNull Priority resultingPriority,
                              @Min(1) @Max(10000) Integer ruleOrder,
                              Boolean active) { }
}
