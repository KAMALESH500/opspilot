package com.opspilot.dto;

import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.Priority;

import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() { }

    /** Optional filters shared by the report and export endpoints. */
    public record ReportFilter(LocalDate from, LocalDate to, Priority priority, AlertCategory category,
                               Long serviceId, Long teamId) { }

    public record DailyStat(String date, long created, long resolved) { }

    public record TeamPerformance(String team, long total, long resolved, double avgResolutionMinutes, long slaBreaches) { }

    public record RecurringIncident(String service, AlertCategory category, long occurrences) { }

    public record IncidentReport(LocalDate from, LocalDate to, long totalIncidents, long resolvedIncidents,
                                 double avgResolutionMinutes, double slaCompliancePct,
                                 List<CommonDtos.LabelValue> priorityDistribution,
                                 List<CommonDtos.LabelValue> categoryDistribution,
                                 List<DailyStat> daily,
                                 List<CommonDtos.LabelValue> monthly,
                                 List<CommonDtos.LabelValue> topServices,
                                 List<TeamPerformance> teamPerformance,
                                 List<RecurringIncident> recurring) { }
}
