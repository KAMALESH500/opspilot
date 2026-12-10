package com.opspilot.mapper;

import com.opspilot.dto.AlertDtos.AlertDto;
import com.opspilot.dto.IncidentDtos.*;
import com.opspilot.dto.MiscDtos.AuditDto;
import com.opspilot.dto.MiscDtos.NotificationDto;
import com.opspilot.dto.RuleDtos.RuleDto;
import com.opspilot.dto.ServiceDtos.ServiceDto;
import com.opspilot.dto.SlaDtos.SlaPolicyDto;
import com.opspilot.dto.TeamDtos.TeamDto;
import com.opspilot.dto.UserDtos.UserDto;
import com.opspilot.entity.*;
import com.opspilot.util.SlaCalculator;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Converts JPA entities to DTOs so entities are never exposed through the API. */
@Component
public class EntityMapper {

    public UserDto toDto(User u) {
        Team t = u.getTeam();
        return new UserDto(u.getId(), u.getUsername(), u.getEmail(), u.getFullName(), u.getRole(),
                t == null ? null : t.getId(), t == null ? null : t.getName(), u.isActive(), u.getCreatedAt());
    }

    public TeamDto toDto(Team t, long openIncidents, long members) {
        int load = (int) Math.min(999, Math.round(100.0 * openIncidents / Math.max(1, t.getMaxCapacity())));
        return new TeamDto(t.getId(), t.getName(), t.getSpecialization(), t.isAvailable(), t.getMaxCapacity(), openIncidents, members, load);
    }

    public ServiceDto toDto(MonitoredService s, long activeAlerts, long openIncidents) {
        return new ServiceDto(s.getId(), s.getName(), s.getDescription(), s.getCategory(), s.getCriticality(), s.getHealthStatus(),
                s.getAvailabilityPct(), s.getLastCheckAt(), s.isCustomerFacing(), s.isActive(), activeAlerts, openIncidents);
    }

    public AlertDto toDto(Alert a, Long incidentId, String incidentRef) {
        return new AlertDto(a.getId(), a.getExternalId(), a.getService().getId(), a.getService().getName(), a.getCategory(),
                a.getDescription(), a.getSeverity(), a.getSourceSystem(), a.getOccurredAt(), a.getMetadata(), a.getStatus(),
                incidentId, incidentRef);
    }

    public IncidentDto toDto(Incident i) {
        Instant now = Instant.now();
        boolean open = i.getStatus().isOpen();
        Team team = i.getAssignedTeam();
        User eng = i.getAssignedEngineer();
        Long remainingResponse = open && i.getRespondedAt() == null ? SlaCalculator.remainingSeconds(i.getResponseDueAt(), now) : null;
        Long remainingResolution = open ? SlaCalculator.remainingSeconds(i.getResolutionDueAt(), now) : null;
        return new IncidentDto(i.getId(), i.getRefNo(), i.getTitle(), i.getDescription(),
                i.getService().getId(), i.getService().getName(), i.getCategory(), i.getSeverity(), i.getPriority(), i.getStatus(),
                team == null ? null : team.getId(), team == null ? null : team.getName(),
                eng == null ? null : eng.getId(), eng == null ? null : eng.getFullName(),
                i.isCustomerImpact(), i.getAffectedServices(), i.getAlertCount(), i.getRootCause(), i.getResolutionNotes(),
                i.getCreatedAt(), i.getUpdatedAt(), i.getRespondedAt(), i.getResolvedAt(), i.getClosedAt(),
                i.getResponseDueAt(), i.getResolutionDueAt(), i.isResponseBreached(), i.isResolutionBreached(), i.getEscalationLevel(),
                remainingResponse, remainingResolution, SlaCalculator.state(i, now));
    }

    public CommentDto toDto(Comment c) {
        return new CommentDto(c.getId(), c.getAuthor().getId(), c.getAuthor().getFullName(), c.getBody(), c.getType(), c.getCreatedAt());
    }

    public HistoryDto toDto(IncidentHistory h) {
        return new HistoryDto(h.getId(), h.getAction(), h.getOldValue(), h.getNewValue(),
                h.getActor() == null ? "System" : h.getActor().getFullName(), h.getCreatedAt());
    }

    public EscalationDto toDto(Escalation e) {
        return new EscalationDto(e.getId(), e.getLevel(), e.getReason(),
                e.getEscalatedToTeam() == null ? null : e.getEscalatedToTeam().getName(), e.getCreatedAt());
    }

    public AssignmentDto toDto(Assignment a) {
        return new AssignmentDto(a.getId(), a.getTeam().getName(), a.getEngineer() == null ? null : a.getEngineer().getFullName(),
                a.getAssignedBy() == null ? "System (auto-assignment)" : a.getAssignedBy().getFullName(), a.getReason(), a.getAssignedAt());
    }

    public SlaPolicyDto toDto(SlaPolicy p) {
        return new SlaPolicyDto(p.getId(), p.getPriority(), p.getPriority().getLabel(), p.getResponseMinutes(), p.getResolutionMinutes(), p.isActive());
    }

    public RuleDto toDto(ClassificationRule r) {
        return new RuleDto(r.getId(), r.getName(), r.getMinSeverity(), r.getMinCriticality(), r.isCustomerImpactRequired(),
                r.getMinAffectedServices(), r.getResultingPriority(), r.getRuleOrder(), r.isActive());
    }

    public NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.isSeen(), n.getIncidentId(), n.getCreatedAt());
    }

    public AuditDto toDto(AuditLog a) {
        return new AuditDto(a.getId(), a.getActorUsername(), a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetails(), a.getIp(), a.getCreatedAt());
    }
}
