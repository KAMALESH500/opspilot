package com.opspilot.dto;

import com.opspilot.enums.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class IncidentDtos {
    private IncidentDtos() { }

    public record IncidentCreateRequest(@NotBlank @Size(max = 200) String title,
                                        @Size(max = 4000) String description,
                                        @NotNull Long serviceId,
                                        @NotNull Severity severity,
                                        Boolean customerImpact,
                                        @Min(1) Integer affectedServices) { }

    /** All fields optional; only non-null values are applied. */
    public record IncidentUpdateRequest(@Size(max = 200) String title,
                                        @Size(max = 4000) String description,
                                        Priority priority,
                                        @Size(max = 4000) String rootCause,
                                        @Size(max = 4000) String resolutionNotes) { }

    public record StatusUpdateRequest(@NotNull IncidentStatus status,
                                      @Size(max = 2000) String note,
                                      @Size(max = 4000) String rootCause,
                                      @Size(max = 4000) String resolutionNotes) { }

    public record AssignRequest(@NotNull Long teamId, Long engineerId, @Size(max = 500) String reason) { }

    public record CommentRequest(@NotBlank @Size(max = 4000) String body, @NotNull CommentType type) { }

    public record ReassignRequest(@NotBlank @Size(max = 500) String reason) { }

    public record IncidentDto(Long id, String refNo, String title, String description,
                              Long serviceId, String serviceName, AlertCategory category, Severity severity,
                              Priority priority, IncidentStatus status,
                              Long assignedTeamId, String assignedTeamName,
                              Long assignedEngineerId, String assignedEngineerName,
                              boolean customerImpact, int affectedServices, int alertCount,
                              String rootCause, String resolutionNotes,
                              Instant createdAt, Instant updatedAt, Instant respondedAt, Instant resolvedAt, Instant closedAt,
                              Instant responseDueAt, Instant resolutionDueAt,
                              boolean responseBreached, boolean resolutionBreached, int escalationLevel,
                              Long remainingResponseSeconds, Long remainingResolutionSeconds, SlaState slaState) { }

    public record CommentDto(Long id, Long authorId, String authorName, String body, CommentType type, Instant createdAt) { }

    public record HistoryDto(Long id, String action, String oldValue, String newValue, String actorName, Instant createdAt) { }

    public record EscalationDto(Long id, int level, String reason, String escalatedToTeam, Instant createdAt) { }

    public record AssignmentDto(Long id, String teamName, String engineerName, String assignedByName, String reason, Instant assignedAt) { }

    public record IncidentDetailDto(IncidentDto incident,
                                    List<AlertDtos.AlertDto> alerts,
                                    List<CommentDto> comments,
                                    List<HistoryDto> history,
                                    List<EscalationDto> escalations,
                                    List<AssignmentDto> assignments,
                                    List<IncidentStatus> allowedTransitions,
                                    boolean canModify) { }

    /** Search/filter options for the incident list. Every field is optional. */
    public record IncidentFilter(String search, Priority priority, IncidentStatus status, Long serviceId,
                                 Long engineerId, Long teamId, Boolean assignedToMe, Boolean openOnly,
                                 java.time.LocalDate from, java.time.LocalDate to, AlertCategory category) { }
}
