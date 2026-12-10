package com.opspilot.service;

import com.opspilot.dto.CommonDtos.LabelValue;
import com.opspilot.dto.ReportDtos.*;
import com.opspilot.dto.SlaDtos.SlaPriorityStat;
import com.opspilot.dto.SlaDtos.SlaStatsDto;
import com.opspilot.entity.Incident;
import com.opspilot.enums.Priority;
import com.opspilot.enums.SlaState;
import com.opspilot.exception.BadRequestException;
import com.opspilot.repository.IncidentRepository;
import com.opspilot.util.CsvWriter;
import com.opspilot.util.SlaCalculator;
import com.opspilot.util.TimeUtil;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** Reports and CSV export (Module 11). Aggregations are written with Java streams. */
@Service
public class ReportService {
    private final IncidentRepository incidents;
    private final SlaService slaService;

    public ReportService(IncidentRepository incidents, SlaService slaService) {
        this.incidents = incidents;
        this.slaService = slaService;
    }

    @Transactional(readOnly = true)
    public IncidentReport build(ReportFilter f) {
        LocalDate to = f.to() == null ? LocalDate.now(TimeUtil.ZONE) : f.to();
        LocalDate from = f.from() == null ? to.minusDays(29) : f.from();
        validateRange(from, to);
        List<Incident> list = load(from, to, f);
        Instant now = Instant.now();

        long resolved = list.stream().filter(i -> !i.getStatus().isOpen()).count();
        double avg = averageResolutionMinutes(list);
        SlaStatsDto sla = slaService.computeStats(list, now);

        List<LabelValue> priority = new ArrayList<>();
        for (Priority p : Priority.values()) priority.add(new LabelValue(p.name(), list.stream().filter(i -> i.getPriority() == p).count()));
        List<LabelValue> category = list.stream().collect(Collectors.groupingBy(i -> i.getCategory().name(), TreeMap::new, Collectors.counting()))
                .entrySet().stream().map(e -> new LabelValue(e.getKey(), e.getValue())).toList();

        Map<LocalDate, Long> created = list.stream().collect(Collectors.groupingBy(i -> TimeUtil.toLocalDate(i.getCreatedAt()), Collectors.counting()));
        Map<LocalDate, Long> resolvedPerDay = list.stream().filter(i -> i.getResolvedAt() != null)
                .collect(Collectors.groupingBy(i -> TimeUtil.toLocalDate(i.getResolvedAt()), Collectors.counting()));
        List<DailyStat> daily = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            daily.add(new DailyStat(d.toString(), created.getOrDefault(d, 0L), resolvedPerDay.getOrDefault(d, 0L)));
        }
        List<LabelValue> monthly = list.stream()
                .collect(Collectors.groupingBy(i -> YearMonth.from(i.getCreatedAt().atZone(TimeUtil.ZONE)), TreeMap::new, Collectors.counting()))
                .entrySet().stream().map(e -> new LabelValue(e.getKey().toString(), e.getValue())).toList();
        List<LabelValue> topServices = list.stream().collect(Collectors.groupingBy(i -> i.getService().getName(), Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(10).map(e -> new LabelValue(e.getKey(), e.getValue())).toList();

        List<TeamPerformance> teams = list.stream()
                .collect(Collectors.groupingBy(i -> i.getAssignedTeam() == null ? "Unassigned" : i.getAssignedTeam().getName(), TreeMap::new, Collectors.toList()))
                .entrySet().stream().map(e -> new TeamPerformance(e.getKey(), e.getValue().size(),
                        e.getValue().stream().filter(i -> !i.getStatus().isOpen()).count(), averageResolutionMinutes(e.getValue()),
                        e.getValue().stream().filter(i -> SlaCalculator.state(i, now) == SlaState.BREACHED).count())).toList();

        List<RecurringIncident> recurring = list.stream()
                .collect(Collectors.groupingBy(i -> i.getService().getName() + "|" + i.getCategory(), Collectors.toList()))
                .values().stream().filter(g -> g.size() >= 2)
                .map(g -> new RecurringIncident(g.get(0).getService().getName(), g.get(0).getCategory(), g.size()))
                .sorted(Comparator.comparingLong(RecurringIncident::occurrences).reversed()).limit(10).toList();

        return new IncidentReport(from, to, list.size(), resolved, avg, sla.compliancePct(), priority, category, daily, monthly,
                topServices, teams, recurring);
    }

    @Transactional(readOnly = true)
    public SlaStatsDto slaReport(ReportFilter f) {
        LocalDate to = f.to() == null ? LocalDate.now(TimeUtil.ZONE) : f.to();
        LocalDate from = f.from() == null ? to.minusDays(29) : f.from();
        validateRange(from, to);
        return slaService.computeStats(load(from, to, f), Instant.now());
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(String type, ReportFilter f) {
        LocalDate to = f.to() == null ? LocalDate.now(TimeUtil.ZONE) : f.to();
        LocalDate from = f.from() == null ? to.minusDays(29) : f.from();
        validateRange(from, to);
        List<Incident> list = load(from, to, f);
        CsvWriter csv = new CsvWriter();
        switch (type == null ? "incidents" : type.toLowerCase(Locale.ROOT)) {
            case "incidents" -> {
                csv.row("Ref", "Title", "Service", "Category", "Priority", "Status", "Team", "Engineer", "Alerts", "Created", "Responded",
                        "Resolved", "Resolution minutes", "SLA response breached", "SLA resolution breached", "Root cause");
                for (Incident i : list) {
                    csv.row(i.getRefNo(), i.getTitle(), i.getService().getName(), i.getCategory(), i.getPriority(), i.getStatus(),
                            i.getAssignedTeam() == null ? "" : i.getAssignedTeam().getName(),
                            i.getAssignedEngineer() == null ? "" : i.getAssignedEngineer().getFullName(),
                            i.getAlertCount(), i.getCreatedAt(), i.getRespondedAt(), i.getResolvedAt(),
                            i.getResolvedAt() == null ? "" : Duration.between(i.getCreatedAt(), i.getResolvedAt()).toMinutes(),
                            i.isResponseBreached(), i.isResolutionBreached(), i.getRootCause());
                }
            }
            case "sla" -> {
                SlaStatsDto s = slaService.computeStats(list, Instant.now());
                csv.row("Priority", "Incidents with SLA", "Breached", "Compliance %");
                for (SlaPriorityStat p : s.byPriority()) csv.row(p.priority(), p.total(), p.breached(), p.compliancePct());
                csv.row("ALL", s.totalIncidents(), s.breachedIncidents(), s.compliancePct());
                csv.row();
                csv.row("Note", s.note());
            }
            case "teams" -> {
                csv.row("Team", "Total", "Resolved", "Avg resolution minutes", "SLA breaches");
                for (TeamPerformance t : build(f).teamPerformance()) csv.row(t.team(), t.total(), t.resolved(), t.avgResolutionMinutes(), t.slaBreaches());
            }
            default -> throw new BadRequestException("Unknown export type '" + type + "'. Use incidents, sla or teams.");
        }
        return csv.toBytes();
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new BadRequestException("'from' must not be after 'to'");
        if (from.plusDays(731).isBefore(to)) throw new BadRequestException("Date range must not exceed two years");
    }

    private double averageResolutionMinutes(List<Incident> list) {
        OptionalDouble avg = list.stream().filter(i -> i.getResolvedAt() != null)
                .mapToLong(i -> Duration.between(i.getCreatedAt(), i.getResolvedAt()).getSeconds()).average();
        return avg.isPresent() ? Math.round(avg.getAsDouble() / 6.0) / 10.0 : 0.0;
    }

    private List<Incident> load(LocalDate from, LocalDate to, ReportFilter f) {
        Specification<Incident> spec = (root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), TimeUtil.startOfDay(from)));
            p.add(cb.lessThan(root.<Instant>get("createdAt"), TimeUtil.endOfDayExclusive(to)));
            if (f.priority() != null) p.add(cb.equal(root.get("priority"), f.priority()));
            if (f.category() != null) p.add(cb.equal(root.get("category"), f.category()));
            if (f.serviceId() != null) p.add(cb.equal(root.get("service").get("id"), f.serviceId()));
            if (f.teamId() != null) p.add(cb.equal(root.get("assignedTeam").get("id"), f.teamId()));
            return cb.and(p.toArray(new Predicate[0]));
        };
        return incidents.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
