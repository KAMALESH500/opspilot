package com.opspilot.dto;

import com.opspilot.enums.AlertCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class TeamDtos {
    private TeamDtos() { }

    public record TeamDto(Long id, String name, AlertCategory specialization, boolean available, int maxCapacity,
                          long openIncidents, long members, int loadPct) { }

    public record TeamRequest(@NotBlank @Size(max = 100) String name,
                              @NotNull AlertCategory specialization,
                              Boolean available,
                              @Min(1) @Max(100) Integer maxCapacity) { }
}
