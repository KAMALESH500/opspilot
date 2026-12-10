package com.opspilot.dto;

import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Criticality;
import com.opspilot.enums.HealthStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ServiceDtos {
    private ServiceDtos() { }

    public record ServiceDto(Long id, String name, String description, AlertCategory category, Criticality criticality,
                             HealthStatus healthStatus, double availabilityPct, Instant lastCheckAt,
                             boolean customerFacing, boolean active, long activeAlerts, long openIncidents) { }

    public record ServiceRequest(@NotBlank @Size(max = 120) String name,
                                 @Size(max = 500) String description,
                                 @NotNull AlertCategory category,
                                 @NotNull Criticality criticality,
                                 Boolean customerFacing,
                                 Boolean active) { }
}
