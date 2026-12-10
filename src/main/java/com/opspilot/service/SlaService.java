package com.opspilot.service;

import com.opspilot.config.AppProperties;
import com.opspilot.dto.SlaDtos.SlaPriorityStat;
import com.opspilot.dto.SlaDtos.SlaStatsDto;
import com.opspilot.entity.*;
import com.opspilot.enums.NotificationType;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Role;
import com.opspilot.enums.SlaState;
import com.opspilot.repository.*;
import com.opspilot.util.SlaCalculator;
import com.opspilot.websocket.RealtimePublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SLA deadlines, breach detection, escalation and compliance statistics (Module 8). */
@Service
public class SlaService {
    public static final String DISCLAIMER =
            "SLA targets are configurable demonstration values, not universal industry standards. Real targets come from your contracts.";

    private final SlaPolicyRepository policies;
    private final IncidentRepository incidents;
    private final EscalationRepository escalations;
    private final IncidentHistoryRepository history;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    private final RealtimePublisher realtime;
    private final AppProperties props;

    public SlaService(SlaPolicyRepository policies, IncidentRepository incidents, EscalationRepository escalations,
                      IncidentHistoryRepository history, UserRepository users, NotificationService notifications,
                      AuditService audit, RealtimePublisher realtime, AppProperties props) {
        this.policies = policies;
        this.incidents = incidents;
        this.escalations = escalations;
        this.history = history;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
        this.realtime = realtime;
        this.props = props;
    }

    /** Sets response/resolution deadlines = createdAt + policy minutes (null deadlines when no active policy). */
    public void applyDeadlines(Incident incident) {
        Instant base = incident.getCreatedAt() != null ? incident.getCreatedAt() : Instant.now();
        Optional<SlaPolicy> policy = policies.findByPriorityAndActiveTrue(incident.getPriority());
        if (policy.isPresent()) {
            incident.setResponseDueAt(base.plus(Duration.ofMinutes(policy.get().getResponseMinutes())));
            incident.setResolutionDueAt(base.plus(Duration.ofMinutes(policy.get().getResolutionMinutes())));
        } else {
            incident.setResponseDueAt(null);
            incident.setResolutionDueAt(null);
        }
    }

    /** Called by the scheduler. Marks breaches and escalates overdue P1/P2 incidents. Returns number of incidents changed. */
    @Transactional
    public int checkBreaches(Instant now) {
        int changed = 0;
        for (Incident i : incidents.findByStatusNotIn(Incident.DONE_STATUSES)) {
            boolean dirty = false;
            if (i.getRespondedAt() == null && !i.isResponseBreached() && i.getResponseDueAt() != null && now.isAfter(i.getResponseDueAt())) {
                markBreach(i, "Response", i.getResponseDueAt());
                i.setResponseBreached(true);
                dirty = true;
            }
            if (!i.isResolutionBreached() && i.getResolutionDueAt() != null && now.isAfter(i.getResolutionDueAt())) {
                markBreach(i, "Resolution", i.getResolutionDueAt());
                i.setResolutionBreached(true);
                dirty = true;
            }
            if ((i.isResponseBreached() || i.isResolutionBreached()) && shouldEscalate(i, now)) {
                escalate(i, now);
                dirty = true;
            }
            if (dirty) {
                incidents.save(i);
                realtime.incidentEvent("SLA_BREACH", i);
                changed++;
            }
        }
        return changed;
    }

    private boolean shouldEscalate(Incident i, Instant now) {
        if (i.getPriority() != Priority.P1 && i.getPriority() != Priority.P2) return false;     // only critical/high incidents escalate
        if (i.getEscalationLevel() >= props.sla().maxEscalationLevel()) return false;
        if (i.getEscalationLevel() == 0) return true;
        Optional<Escalation> last = escalations.findFirstByIncident_IdOrderByCreatedAtDesc(i.getId());
        return last.isEmpty() || Duration.between(last.get().getCreatedAt(), now).toMinutes() >= props.sla().escalationIntervalMinutes();
    }

    private void markBreach(Incident i, String kind, Instant due) {
        IncidentHistory h = new IncidentHistory();
        h.setIncident(i);
        h.setAction("SLA_BREACH");
        h.setNewValue(kind + " SLA breached (deadline " + due + ")");
        history.save(h);
        audit.log("SLA_BREACH", "Incident", i.getId(), i.getRefNo() + ": " + kind + " SLA breached");
        List<User> recipients = new ArrayList<>(users.findByRoleAndActiveTrue(Role.ADMIN));
        if (i.getAssignedEngineer() != null) recipients.add(i.getAssignedEngineer());
        notifications.notifyUsers(recipients, "SLA breach: " + i.getRefNo(),
                kind + " SLA breached for " + i.getPriority() + " incident \"" + i.getTitle() + "\"", NotificationType.WARNING, i.getId());
    }

    private void escalate(Incident i, Instant now) {
        int level = i.getEscalationLevel() + 1;
        String reason = i.getPriority() + " incident overdue (" + (i.isResolutionBreached() ? "resolution" : "response") + " SLA breached) - escalation level " + level;
        Escalation e = new Escalation();
        e.setIncident(i);
        e.setLevel(level);
        e.setReason(reason);
        e.setEscalatedToTeam(i.getAssignedTeam());
        escalations.save(e);
        i.setEscalationLevel(level);

        IncidentHistory h = new IncidentHistory();
        h.setIncident(i);
        h.setAction("ESCALATED");
        h.setNewValue("Level " + level + ": " + reason);
        history.save(h);
        audit.log("ESCALATED", "Incident", i.getId(), i.getRefNo() + " escalated to level " + level);

        List<User> recipients = new ArrayList<>(users.findByRoleAndActiveTrue(Role.ADMIN));
        if (i.getAssignedTeam() != null) recipients.addAll(users.findByTeamIdAndRoleAndActiveTrue(i.getAssignedTeam().getId(), Role.ENGINEER));
        notifications.notifyUsers(recipients, "ESCALATION L" + level + ": " + i.getRefNo(), reason, NotificationType.CRITICAL, i.getId());
    }

    /** Compliance statistics for any list of incidents (also used by reports). Pure calculation. */
    public SlaStatsDto computeStats(List<Incident> list, Instant now) {
        long total = 0, breached = 0, respBreaches = 0, resBreaches = 0, atRisk = 0;
        long[] perTotal = new long[Priority.values().length];
        long[] perBreached = new long[Priority.values().length];
        for (Incident i : list) {
            SlaState state = SlaCalculator.state(i, now);
            if (state == SlaState.NO_POLICY) continue;
            total++;
            perTotal[i.getPriority().ordinal()]++;
            if (state == SlaState.BREACHED) {
                breached++;
                perBreached[i.getPriority().ordinal()]++;
            }
            if (state == SlaState.AT_RISK) atRisk++;
            if (i.isResponseBreached()) respBreaches++;
            if (i.isResolutionBreached()) resBreaches++;
        }
        List<SlaPriorityStat> byPriority = new ArrayList<>();
        for (Priority p : Priority.values()) {
            byPriority.add(new SlaPriorityStat(p, perTotal[p.ordinal()], perBreached[p.ordinal()], pct(perTotal[p.ordinal()], perBreached[p.ordinal()])));
        }
        return new SlaStatsDto(total, breached, respBreaches, resBreaches, atRisk, pct(total, breached), byPriority, DISCLAIMER);
    }

    private static double pct(long total, long breached) {
        if (total == 0) return 100.0;
        return Math.round(10000.0 * (total - breached) / total) / 100.0;
    }

    @Transactional(readOnly = true)
    public SlaStatsDto stats() {
        return computeStats(incidents.findAll(), Instant.now());
    }
}
