package com.opspilot.dto;

import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.AlertStatus;
import com.opspilot.enums.Severity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;

public final class AlertDtos {
    private AlertDtos() { }

    /** Body of POST /api/alerts (what a monitoring tool sends). */
    public record AlertRequest(@Size(max = 100) String externalId,
                               @NotBlank @Size(max = 120) String serviceName,
                               @NotNull AlertCategory category,
                               @NotBlank @Size(max = 1000) String description,
                               @NotNull Severity severity,
                               @NotBlank @Size(max = 100) String sourceSystem,
                               Instant timestamp,
                               Map<String, String> metadata) { }

    public record AlertDto(Long id, String externalId, Long serviceId, String serviceName, AlertCategory category,
                           String description, Severity severity, String sourceSystem, Instant occurredAt,
                           String metadata, AlertStatus status, Long incidentId, String incidentRef) { }

    public record AlertIngestResult(AlertDto alert, Long incidentId, String incidentRef, boolean duplicate,
                                    boolean newIncident, String message) { }

    public record SimulateRequest(String scenario, @Min(1) @Max(10) Integer count) { }

    public record ScenarioDto(String code, String label, String serviceName, AlertCategory category,
                              Severity severity, String description) { }
}
