package com.opspilot.service;

import com.opspilot.dto.CommonDtos.LabelValue;
import com.opspilot.dto.DashboardDtos.*;
import com.opspilot.entity.Incident;
import com.opspilot.entity.IncidentHistory;
import com.opspilot.entity.Team;
import com.opspilot.entity.User;
import com.opspilot.enums.*;
import com.opspilot.repository.*;
import com.opspilot.security.CurrentUser;
import com.opspilot.util.SlaCalculator;
import com.opspilot.util.TimeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Live statistics for the dashboards (Module 9). Everything is computed from the database on each call. */
@Service
public class DashboardService {
    private final IncidentRepository incidents;
    private final MonitoredServiceRepository services;
    private final TeamRepository teams;
    private final IncidentAlertRepository links;
    private final IncidentHistoryRepository history;
    private final CurrentUser currentUser;

    public DashboardService(IncidentRepository incidents, MonitoredServiceRepository services, TeamRepository teams,
                            IncidentAlertRepository links, IncidentHistoryRepository history, CurrentUser currentUser) {
        this.incidents = incidents;
        this.services = services;
        this.teams = teams;
        this.links = links;
        this.history = history;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public SummaryDto summary() {
        long resolved = incidents.countByStatus(IncidentStatus.RESOLVED) + incidents.countByStatus(IncidentStatus.CLOSED);
        return new SummaryDto(incidents.count(), incidents.countByStatusNotIn(Incident.DONE_STATUSES),
                incidents.countByPriorityAndStatusNotIn(Priority.P1, Incident.DONE_STATUSES), resolved,
                incidents.countByResponseBreachedTrueOrResolutionBreachedTrue(), services.countByActiveTrue(),
                incidents.countByStatus(IncidentStatus.NEW));
    }

    @Transactional(readOnly = true)
    public List<LabelValue> priorityDistribution() { return distribution(incidents.countGroupedByPriority(), Priority.values()); }

    @Transactional(readOnly = true)
    public List<LabelValue> statusDistribution() { return distribution(incidents.countGroupedByStatus(), IncidentStatus.values()); }

    @Transactional(readOnly = true)
    public List<LabelValue> categoryDistribution() { return distribution(incidents.countGroupedByCategory(), AlertCategory.values()); }

    /** Turns [[enum, count], ...] rows into a list that contains every enum constant (0 when absent). */
    private <E extends Enum<E>> List<LabelValue> distribution(List<Object[]> rows, E[] all) {
        Map<Enum<?>, Long> counts = new HashMap<>();
        for (Object[] row : rows) counts.put((Enum<?>) row[0], ((Number) row[1]).longValue());
        List<LabelValue> out = new ArrayList<>();
        for (E e : all) out.add(new LabelValue(e.name(), counts.getOrDefault(e, 0L)));
        return out;
    }

    @Transactional(readOnly = true)
    public List<TeamWorkload> teamWorkload() {
        List<TeamWorkload> out = new ArrayList<>();
        for (Team t : teams.findAllByOrderByNameAsc()) {
            long open = incidents.countByAssignedTeam_IdAndStatusNotIn(t.getId(), Incident.DONE_STATUSES);
            int pct = (int) Math.min(999, Math.round(100.0 * open / Math.max(1, t.getMaxCapacity())));
            out.add(new TeamWorkload(t.getId(), t.getName(), open, t.getMaxCapacity(), pct));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<ServiceHealthDto> serviceHealth() {
        return services.findAllByOrderByNameAsc().stream()
                .filter(s -> s.isActive())
                .map(s -> new ServiceHealthDto(s.getId(), s.getName(), s.getCategory(), s.getCriticality(), s.getHealthStatus(),
                        s.getAvailabilityPct(), s.getLastCheckAt(),
                        links.countByAlert_Service_IdAndIncident_StatusNotIn(s.getId(), Incident.DONE_STATUSES)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrendPoint> trends(int days) {
        int n = Math.min(Math.max(days, 1), 90);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDate first = today.minusDays(n - 1L);
        Instant since = TimeUtil.startOfDay(first);
        Map<LocalDate, Long> created = incidents.findByCreatedAtGreaterThanEqual(since).stream()
                .collect(Collectors.groupingBy(i -> TimeUtil.toLocalDate(i.getCreatedAt()), Collectors.counting()));
        Map<LocalDate, Long> resolved = incidents.findByResolvedAtGreaterThanEqual(since).stream()
                .collect(Collectors.groupingBy(i -> TimeUtil.toLocalDate(i.getResolvedAt()), Collectors.counting()));
        List<TrendPoint> out = new ArrayList<>();
        for (LocalDate d = first; !d.isAfter(today); d = d.plusDays(1)) {
            out.add(new TrendPoint(d.toString(), created.getOrDefault(d, 0L), resolved.getOrDefault(d, 0L)));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<ActivityDto> recentActivity() {
        List<ActivityDto> out = new ArrayList<>();
        for (IncidentHistory h : history.findTop15ByOrderByCreatedAtDesc()) {
            String desc = h.getNewValue() != null ? (h.getOldValue() != null ? h.getOldValue() + " -> " + h.getNewValue() : h.getNewValue()) : "";
            out.add(new ActivityDto(h.getId(), h.getIncident().getId(), h.getIncident().getRefNo(), h.getAction(), desc,
                    h.getActor() == null ? "System" : h.getActor().getFullName(), h.getCreatedAt()));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public MySummaryDto mySummary() {
        User me = currentUser.require();
        Instant now = Instant.now();
        List<Incident> open = incidents.findByAssignedEngineer_IdAndStatusNotIn(me.getId(), Incident.DONE_STATUSES);
        long critical = open.stream().filter(i -> i.getPriority() == Priority.P1).count();
        long atRisk = open.stream().filter(i -> SlaCalculator.state(i, now) == SlaState.AT_RISK).count();
        long breached = open.stream().filter(i -> SlaCalculator.state(i, now) == SlaState.BREACHED).count();
        long resolved = incidents.findByResolvedAtGreaterThanEqual(now.minusSeconds(7L * 24 * 3600)).stream()
                .filter(i -> i.getAssignedEngineer() != null && i.getAssignedEngineer().getId().equals(me.getId())).count();
        return new MySummaryDto(open.size(), critical, atRisk, breached, resolved);
    }
}
