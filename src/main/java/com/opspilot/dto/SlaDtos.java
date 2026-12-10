package com.opspilot.dto;

import com.opspilot.enums.Priority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class SlaDtos {
    private SlaDtos() { }

    public record SlaPolicyDto(Long id, Priority priority, String priorityLabel, int responseMinutes,
                               int resolutionMinutes, boolean active) { }

    public record SlaPolicyRequest(@NotNull Priority priority,
                                   @NotNull @Min(1) Integer responseMinutes,
                                   @NotNull @Min(2) Integer resolutionMinutes,
                                   Boolean active) { }

    public record SlaPriorityStat(Priority priority, long total, long breached, double compliancePct) { }

    public record SlaStatsDto(long totalIncidents, long breachedIncidents, long responseBreaches, long resolutionBreaches,
                              long atRiskIncidents, double compliancePct, List<SlaPriorityStat> byPriority,
                              String note) { }
}
