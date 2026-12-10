package com.opspilot.dto;

import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Criticality;
import com.opspilot.enums.HealthStatus;

import java.time.Instant;

public final class DashboardDtos {
    private DashboardDtos() { }

    public record SummaryDto(long totalIncidents, long openIncidents, long criticalIncidents, long resolvedIncidents,
                             long slaBreaches, long activeServices, long unassignedIncidents) { }

    public record MySummaryDto(long assignedOpen, long criticalOpen, long atRisk, long breached, long resolvedLast7Days) { }

    public record TrendPoint(String date, long created, long resolved) { }

    public record TeamWorkload(Long teamId, String team, long openIncidents, int capacity, int loadPct) { }

    public record ServiceHealthDto(Long id, String name, AlertCategory category, Criticality criticality,
                                   HealthStatus healthStatus, double availabilityPct, Instant lastCheckAt,
                                   long activeAlerts) { }

    public record ActivityDto(Long id, Long incidentId, String incidentRef, String action, String description,
                              String actorName, Instant createdAt) { }
}
