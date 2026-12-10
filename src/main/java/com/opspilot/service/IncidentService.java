package com.opspilot.service;

import com.opspilot.config.AppProperties;
import com.opspilot.dto.AlertDtos.AlertDto;
import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.dto.IncidentDtos.*;
import com.opspilot.entity.*;
import com.opspilot.enums.*;
import com.opspilot.exception.BadRequestException;
import com.opspilot.exception.ConflictException;
import com.opspilot.exception.ForbiddenException;
import com.opspilot.exception.InvalidStatusTransitionException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.*;
import com.opspilot.security.CurrentUser;
import com.opspilot.util.TimeUtil;
import com.opspilot.websocket.RealtimePublisher;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Incident lifecycle, assignment, comments and history (Modules 5-7, 10).
 * Authorization is enforced here as well as in the controller: engineers may only act on incidents that are
 * assigned to them (or to their team and not yet claimed).
 */
@Service
public class IncidentService {
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt", "updatedAt", "updatedAt", "priority", "priority", "status", "status",
            "title", "title", "refNo", "refNo", "alertCount", "alertCount", "service", "service.name");

    private final IncidentRepository incidents;
    private final IncidentAlertRepository links;
    private final AssignmentRepository assignments;
    private final CommentRepository comments;
    private final IncidentHistoryRepository history;
    private final EscalationRepository escalations;
    private final UserRepository users;
    private final TeamRepository teams;
    private final MonitoredServiceRepository services;
    private final ClassificationRuleRepository ruleRepo;
    private final PriorityClassificationEngine classifier;
    private final AssignmentService assignmentService;
    private final SlaService sla;
    private final NotificationService notifications;
    private final AuditService audit;
    private final RealtimePublisher realtime;
    private final DuplicateDetectionService dedupe;
    private final HealthMonitorService health;
    private final CurrentUser currentUser;
    private final EntityMapper mapper;
    private final AppProperties props;

    public IncidentService(IncidentRepository incidents, IncidentAlertRepository links, AssignmentRepository assignments,
                           CommentRepository comments, IncidentHistoryRepository history, EscalationRepository escalations,
                           UserRepository users, TeamRepository teams, MonitoredServiceRepository services,
                           ClassificationRuleRepository ruleRepo, PriorityClassificationEngine classifier,
                           AssignmentService assignmentService, SlaService sla, NotificationService notifications,
                           AuditService audit, RealtimePublisher realtime, DuplicateDetectionService dedupe,
                           HealthMonitorService health, CurrentUser currentUser, EntityMapper mapper, AppProperties props) {
        this.incidents = incidents;
        this.links = links;
        this.assignments = assignments;
        this.comments = comments;
        this.history = history;
        this.escalations = escalations;
        this.users = users;
        this.teams = teams;
        this.services = services;
        this.ruleRepo = ruleRepo;
        this.classifier = classifier;
        this.assignmentService = assignmentService;
        this.sla = sla;
        this.notifications = notifications;
        this.audit = audit;
        this.realtime = realtime;
        this.dedupe = dedupe;
        this.health = health;
        this.currentUser = currentUser;
        this.mapper = mapper;
        this.props = props;
    }

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public PageResponse<IncidentDto> search(IncidentFilter f, int page, int size, String sort, String dir) {
        User me = currentUser.require();
        Sort.Direction direction = "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String path = SORT_FIELDS.getOrDefault(sort == null ? "createdAt" : sort, "createdAt");
        PageRequest pr = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(direction, path).and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Incident> result = incidents.findAll(toSpec(f, me), pr);
        return PageResponse.of(result, result.getContent().stream().map(mapper::toDto).toList());
    }

    private Specification<Incident> toSpec(IncidentFilter f, User me) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.search() != null && !f.search().isBlank()) {
                String like = "%" + f.search().trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("refNo")), like),
                        cb.like(cb.lower(root.get("service").get("name")), like)));
            }
            if (f.priority() != null) p.add(cb.equal(root.get("priority"), f.priority()));
            if (f.status() != null) p.add(cb.equal(root.get("status"), f.status()));
            if (f.category() != null) p.add(cb.equal(root.get("category"), f.category()));
            if (f.serviceId() != null) p.add(cb.equal(root.get("service").get("id"), f.serviceId()));
            if (f.engineerId() != null) p.add(cb.equal(root.get("assignedEngineer").get("id"), f.engineerId()));
            if (f.teamId() != null) p.add(cb.equal(root.get("assignedTeam").get("id"), f.teamId()));
            if (Boolean.TRUE.equals(f.assignedToMe())) p.add(cb.equal(root.get("assignedEngineer").get("id"), me.getId()));
            if (Boolean.TRUE.equals(f.openOnly())) p.add(cb.not(root.get("status").in(Incident.DONE_STATUSES)));
            if (f.from() != null) p.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), TimeUtil.startOfDay(f.from())));
            if (f.to() != null) p.add(cb.lessThan(root.<Instant>get("createdAt"), TimeUtil.endOfDayExclusive(f.to())));
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public IncidentDetailDto get(Long id) {
        Incident i = find(id);
        User me = currentUser.require();
        List<AlertDto> alerts = links.findByIncident_IdOrderByLinkedAtDesc(id).stream()
                .map(l -> mapper.toDto(l.getAlert(), i.getId(), i.getRefNo())).toList();
        return new IncidentDetailDto(mapper.toDto(i), alerts,
                comments.findByIncident_IdOrderByCreatedAtAsc(id).stream().map(mapper::toDto).toList(),
                history.findByIncident_IdOrderByCreatedAtDesc(id).stream().map(mapper::toDto).toList(),
                escalations.findByIncident_IdOrderByCreatedAtDesc(id).stream().map(mapper::toDto).toList(),
                assignments.findByIncident_IdOrderByAssignedAtDesc(id).stream().map(mapper::toDto).toList(),
                allowedTransitions(i, me), canModify(me, i));
    }

    @Transactional(readOnly = true)
    public List<HistoryDto> history(Long id) {
        find(id);
        return history.findByIncident_IdOrderByCreatedAtDesc(id).stream().map(mapper::toDto).toList();
    }

    // ------------------------------------------------------------------ creation

    @Transactional
    public IncidentDto create(IncidentCreateRequest r) {
        User me = currentUser.require();
        MonitoredService service = services.findById(r.serviceId()).orElseThrow(() -> new NotFoundException("Service not found"));
        Instant now = Instant.now();
        Incident i = new Incident();
        i.setRefNo(nextRef());
        i.setTitle(r.title().trim());
        i.setDescription(r.description());
        i.setService(service);
        i.setCategory(service.getCategory());
        i.setSeverity(r.severity());
        i.setCustomerImpact(Boolean.TRUE.equals(r.customerImpact()));
        i.setAffectedServices(r.affectedServices() == null ? 1 : r.affectedServices());
        i.setCreatedBy(me);
        i.setCreatedAt(now);
        i.setLastAlertAt(now);
        i.setStatus(IncidentStatus.NEW);

        PriorityClassificationEngine.Result c = classify(i, service);
        i.setPriority(c.priority());
        sla.applyDeadlines(i);
        i = incidents.save(i);
        record(i, "INCIDENT_CREATED", null, "Created manually | " + c.reason(), me);
        autoAssign(i);
        audit.log("INCIDENT_CREATED", "Incident", i.getId(), i.getRefNo() + " created manually (" + i.getPriority() + ")");
        notifyCreated(i);
        health.applyStatus(service);
        realtime.incidentEvent("INCIDENT_CREATED", i);
        return mapper.toDto(i);
    }

    /** Creates an incident for the first alert of a problem (called by AlertService). */
    @Transactional
    public Incident createFromAlert(Alert alert, MonitoredService service, Instant now) {
        Incident i = new Incident();
        i.setRefNo(nextRef());
        i.setTitle(TimeUtil.cut(service.getName() + ": " + alert.getDescription(), 200));
        i.setDescription(alert.getDescription() + "\n\nFirst reported by: " + alert.getSourceSystem());
        i.setService(service);
        i.setCategory(alert.getCategory());
        i.setSeverity(alert.getSeverity());
        i.setCustomerImpact(service.isCustomerFacing() && alert.getSeverity().getWeight() >= Severity.HIGH.getWeight());
        i.setFingerprint(alert.getFingerprint());
        i.setAlertCount(1);
        i.setCreatedAt(now);
        i.setLastAlertAt(now);
        i.setStatus(IncidentStatus.NEW);

        PriorityClassificationEngine.Result c = classify(i, service);
        i.setPriority(c.priority());
        i.setAffectedServices(affectedServices(i, service, now));
        sla.applyDeadlines(i);
        i = incidents.save(i);
        links.save(newLink(i, alert));
        record(i, "INCIDENT_CREATED", null, "Created from alert " + alert.getExternalId() + " | " + c.reason(), currentUser.find().orElse(null));
        autoAssign(i);
        audit.log("INCIDENT_CREATED", "Incident", i.getId(), i.getRefNo() + " created from alert " + alert.getExternalId() + " (" + i.getPriority() + ")");
        notifyCreated(i);
        realtime.incidentEvent("INCIDENT_CREATED", i);
        return i;
    }

    /** Links a duplicate alert to an existing incident and re-evaluates its priority (never lowers it). */
    @Transactional
    public Incident correlateAlert(Incident i, Alert alert, Instant now) {
        links.save(newLink(i, alert));
        i.setAlertCount(i.getAlertCount() + 1);
        i.setLastAlertAt(now);
        i.setSeverity(Severity.max(i.getSeverity(), alert.getSeverity()));
        MonitoredService service = i.getService();
        if (service.isCustomerFacing() && i.getSeverity().getWeight() >= Severity.HIGH.getWeight()) i.setCustomerImpact(true);
        i.setAffectedServices(Math.max(i.getAffectedServices(), affectedServices(i, service, now)));

        record(i, "ALERT_CORRELATED", null, "Alert " + alert.getExternalId() + " linked (total alerts: " + i.getAlertCount() + ")", currentUser.find().orElse(null));
        PriorityClassificationEngine.Result c = classify(i, service);
        if (c.priority().isMoreUrgentThan(i.getPriority())) {
            record(i, "PRIORITY_CHANGED", i.getPriority().name(), c.priority() + " (auto: " + c.reason() + ")", null);
            i.setPriority(c.priority());
            sla.applyDeadlines(i);
            notifications.notifyUsers(recipients(i), "Priority raised: " + i.getRefNo(),
                    i.getRefNo() + " is now " + i.getPriority() + " after additional alerts", NotificationType.WARNING, i.getId());
        }
        i = incidents.save(i);
        realtime.incidentEvent("ALERT_CORRELATED", i);
        return i;
    }

    // ------------------------------------------------------------------ updates

    @Transactional
    public IncidentDto update(Long id, IncidentUpdateRequest r) {
        User me = currentUser.require();
        Incident i = find(id);
        ensureCanModify(me, i);
        if (i.getStatus() == IncidentStatus.CLOSED) throw new ConflictException("Incident is closed. Reopen it before editing.");
        if (r.title() != null && !r.title().isBlank() && !r.title().trim().equals(i.getTitle())) {
            record(i, "TITLE_CHANGED", i.getTitle(), r.title().trim(), me);
            i.setTitle(r.title().trim());
        }
        if (r.description() != null) i.setDescription(r.description());
        if (r.priority() != null && r.priority() != i.getPriority()) {
            record(i, "PRIORITY_CHANGED", i.getPriority().name(), r.priority().name() + " (manual)", me);
            i.setPriority(r.priority());
            sla.applyDeadlines(i);
            audit.log("PRIORITY_CHANGED", "Incident", i.getId(), i.getRefNo() + " priority set to " + r.priority());
        }
        if (r.rootCause() != null && !r.rootCause().equals(i.getRootCause())) {
            record(i, "ROOT_CAUSE_RECORDED", null, TimeUtil.cut(r.rootCause(), 300), me);
            i.setRootCause(r.rootCause());
        }
        if (r.resolutionNotes() != null && !r.resolutionNotes().equals(i.getResolutionNotes())) {
            record(i, "RESOLUTION_NOTES_RECORDED", null, TimeUtil.cut(r.resolutionNotes(), 300), me);
            i.setResolutionNotes(r.resolutionNotes());
        }
        i = incidents.save(i);
        realtime.incidentEvent("INCIDENT_UPDATED", i);
        return mapper.toDto(i);
    }

    @Transactional
    public IncidentDto changeStatus(Long id, StatusUpdateRequest r) {
        User me = currentUser.require();
        Incident i = find(id);
        ensureCanModify(me, i);
        IncidentStatus from = i.getStatus();
        IncidentStatus to = r.status();

        if (!from.canTransitionTo(to)) throw new InvalidStatusTransitionException(from, to);
        if (to == IncidentStatus.ASSIGNED) throw new BadRequestException("Use the assignment action to assign an incident");
        boolean reopen = from.isReopen(to);
        if (from == IncidentStatus.CLOSED && me.getRole() != Role.ADMIN) throw new ForbiddenException("Only an administrator can reopen a closed incident");
        if (reopen && (r.note() == null || r.note().isBlank())) throw new BadRequestException("A reason (note) is required to reopen an incident");

        Instant now = Instant.now();
        if (r.rootCause() != null && !r.rootCause().isBlank()) i.setRootCause(r.rootCause().trim());
        if (r.resolutionNotes() != null && !r.resolutionNotes().isBlank()) i.setResolutionNotes(r.resolutionNotes().trim());

        switch (to) {
            case ACKNOWLEDGED -> {
                if (i.getRespondedAt() == null) i.setRespondedAt(now);
                if (i.getAssignedEngineer() == null && me.getRole() == Role.ENGINEER) i.setAssignedEngineer(me);   // claim
            }
            case RESOLVED -> {
                if (i.getResolutionNotes() == null || i.getResolutionNotes().isBlank()) {
                    throw new BadRequestException("Resolution notes are required to resolve an incident");
                }
                i.setResolvedAt(now);
                if (!i.isResolutionBreached() && i.getResolutionDueAt() != null && now.isAfter(i.getResolutionDueAt())) i.setResolutionBreached(true);
                dedupe.forget(i.getFingerprint());
            }
            case CLOSED -> i.setClosedAt(now);
            case IN_PROGRESS -> {
                if (reopen) {
                    i.setResolvedAt(null);
                    i.setClosedAt(null);
                    dedupe.remember(i.getFingerprint(), i.getId());
                }
            }
            default -> { }
        }
        i.setStatus(to);
        record(i, reopen ? "REOPENED" : "STATUS_CHANGED", from.name(), to.name(), me);
        if (r.note() != null && !r.note().isBlank()) saveComment(i, me, r.note().trim(), CommentType.NOTE);
        if (to == IncidentStatus.RESOLVED && i.getRootCause() != null) record(i, "ROOT_CAUSE_RECORDED", null, TimeUtil.cut(i.getRootCause(), 300), me);
        i = incidents.save(i);

        audit.log(reopen ? "INCIDENT_REOPENED" : "STATUS_CHANGED", "Incident", i.getId(), i.getRefNo() + ": " + from + " -> " + to);
        if (to == IncidentStatus.RESOLVED || to == IncidentStatus.CLOSED || reopen) {
            health.applyStatus(i.getService());
            notifications.notifyUsers(recipients(i), (reopen ? "Reopened: " : to == IncidentStatus.RESOLVED ? "Resolved: " : "Closed: ") + i.getRefNo(),
                    i.getRefNo() + " moved from " + from + " to " + to + " by " + me.getFullName(),
                    reopen ? NotificationType.WARNING : NotificationType.SUCCESS, i.getId());
        }
        realtime.incidentEvent("STATUS_CHANGED", i);
        return mapper.toDto(i);
    }

    @Transactional
    public IncidentDto assign(Long id, AssignRequest r) {
        User me = currentUser.require();
        if (me.getRole() != Role.ADMIN) throw new ForbiddenException("Only an administrator can assign incidents");
        Incident i = find(id);
        if (!i.getStatus().isOpen()) throw new ConflictException("A resolved or closed incident cannot be reassigned");
        Team team = teams.findById(r.teamId()).orElseThrow(() -> new NotFoundException("Team not found"));
        if (!team.isAvailable()) throw new BadRequestException("The selected team is currently unavailable");
        User engineer = null;
        if (r.engineerId() != null) {
            engineer = users.findById(r.engineerId()).orElseThrow(() -> new NotFoundException("Engineer not found"));
            if (engineer.getRole() != Role.ENGINEER || !engineer.isActive()) throw new BadRequestException("Selected user is not an active engineer");
            if (engineer.getTeam() == null || !engineer.getTeam().getId().equals(team.getId())) {
                throw new BadRequestException("The engineer does not belong to the selected team");
            }
        }
        String before = describeAssignee(i);
        i.setAssignedTeam(team);
        i.setAssignedEngineer(engineer);
        if (i.getStatus() == IncidentStatus.NEW) {
            i.setStatus(IncidentStatus.ASSIGNED);
            record(i, "STATUS_CHANGED", IncidentStatus.NEW.name(), IncidentStatus.ASSIGNED.name(), me);
        }
        saveAssignment(i, team, engineer, me, r.reason() == null || r.reason().isBlank() ? "Manual assignment" : r.reason().trim());
        record(i, "ASSIGNMENT_CHANGED", before, describeAssignee(i), me);
        i = incidents.save(i);
        audit.log("ASSIGNMENT_CHANGED", "Incident", i.getId(), i.getRefNo() + " -> " + describeAssignee(i));
        notifications.notifyUsers(assigneesOf(i), "Incident assigned: " + i.getRefNo(),
                i.getPriority() + " \"" + i.getTitle() + "\" was assigned to " + describeAssignee(i), NotificationType.INFO, i.getId());
        realtime.incidentEvent("ASSIGNMENT_CHANGED", i);
        return mapper.toDto(i);
    }

    @Transactional
    public void addComment(Long id, CommentRequest r) {
        User me = currentUser.require();
        Incident i = find(id);
        ensureCanModify(me, i);
        if (i.getStatus() == IncidentStatus.CLOSED) throw new ConflictException("Incident is closed. Reopen it before commenting.");
        String body = r.body().trim();
        saveComment(i, me, body, r.type());
        if (r.type() == CommentType.ROOT_CAUSE) {
            i.setRootCause(body);
            record(i, "ROOT_CAUSE_RECORDED", null, TimeUtil.cut(body, 300), me);
        } else if (r.type() == CommentType.RESOLUTION) {
            i.setResolutionNotes(body);
            record(i, "RESOLUTION_NOTES_RECORDED", null, TimeUtil.cut(body, 300), me);
        } else {
            record(i, "COMMENT_ADDED", null, TimeUtil.cut(body, 300), me);
        }
        incidents.save(i);
        audit.log("COMMENT_ADDED", "Incident", i.getId(), i.getRefNo() + " " + r.type());
        realtime.incidentEvent("COMMENT_ADDED", i);
    }

    /** An engineer asks an administrator to reassign the incident (Module 3, engineer role). */
    @Transactional
    public void requestReassignment(Long id, ReassignRequest r) {
        User me = currentUser.require();
        Incident i = find(id);
        if (me.getRole() != Role.ENGINEER) throw new ForbiddenException("Only engineers can request reassignment");
        ensureCanModify(me, i);
        if (!i.getStatus().isOpen()) throw new ConflictException("Incident is already resolved or closed");
        saveComment(i, me, "Reassignment requested: " + r.reason().trim(), CommentType.NOTE);
        record(i, "REASSIGN_REQUESTED", null, TimeUtil.cut(r.reason().trim(), 300), me);
        audit.log("REASSIGN_REQUESTED", "Incident", i.getId(), i.getRefNo() + ": " + r.reason());
        notifications.notifyAdmins("Reassignment requested: " + i.getRefNo(),
                me.getFullName() + " asked to reassign " + i.getRefNo() + ": " + r.reason(), NotificationType.WARNING, i.getId());
        realtime.incidentEvent("REASSIGN_REQUESTED", i);
    }

    // ------------------------------------------------------------------ rules / helpers

    /** Statuses the given user may move this incident to right now (used by the UI and validated again on update). */
    public List<IncidentStatus> allowedTransitions(Incident i, User me) {
        if (!canModify(me, i)) return List.of();
        List<IncidentStatus> out = new ArrayList<>();
        for (IncidentStatus next : i.getStatus().allowedNext()) {
            if (next == IncidentStatus.ASSIGNED) continue;                                         // via assignment only
            if (i.getStatus() == IncidentStatus.CLOSED && me.getRole() != Role.ADMIN) continue;    // admin-only reopen
            out.add(next);
        }
        return out;
    }

    /** ADMIN: always. ENGINEER: the assigned engineer, or any member of the assigned team while nobody has claimed it. */
    public boolean canModify(User me, Incident i) {
        if (me.getRole() == Role.ADMIN) return true;
        if (me.getRole() != Role.ENGINEER) return false;
        User assigned = i.getAssignedEngineer();
        if (assigned != null) return assigned.getId().equals(me.getId());
        return i.getAssignedTeam() != null && me.getTeam() != null && i.getAssignedTeam().getId().equals(me.getTeam().getId());
    }

    private void ensureCanModify(User me, Incident i) {
        if (!canModify(me, i)) throw new ForbiddenException("Only an administrator or the engineer assigned to this incident can modify it");
    }

    private PriorityClassificationEngine.Result classify(Incident i, MonitoredService service) {
        int affected = Math.max(i.getAffectedServices(), 1);
        return classifier.classify(new PriorityClassificationEngine.Input(i.getSeverity(), service.getCriticality(), i.isCustomerImpact(), affected),
                ruleRepo.findByActiveTrueOrderByRuleOrderAsc());
    }

    private int affectedServices(Incident i, MonitoredService service, Instant now) {
        long others = incidents.countOtherAffectedServices(i.getCategory(), Incident.DONE_STATUSES,
                now.minus(dedupe.window()), service.getId());
        return (int) others + 1;
    }

    private void autoAssign(Incident i) {
        AssignmentService.Decision d = assignmentService.decide(i.getCategory(), i.getPriority());
        if (d.team() == null) {
            record(i, "AUTO_ASSIGN_FAILED", null, d.reason(), null);
            return;
        }
        i.setAssignedTeam(d.team());
        i.setAssignedEngineer(d.engineer());
        i.setStatus(IncidentStatus.ASSIGNED);
        saveAssignment(i, d.team(), d.engineer(), null, d.reason());
        record(i, "STATUS_CHANGED", IncidentStatus.NEW.name(), IncidentStatus.ASSIGNED.name(), null);
        record(i, "ASSIGNMENT_CHANGED", null, describeAssignee(i) + " (" + d.reason() + ")", null);
        incidents.save(i);
    }

    private void notifyCreated(Incident i) {
        NotificationType type = i.getPriority() == Priority.P1 ? NotificationType.CRITICAL
                : i.getPriority() == Priority.P2 ? NotificationType.WARNING : NotificationType.INFO;
        List<User> to = new ArrayList<>(recipients(i));
        notifications.notifyUsers(to, "New " + i.getPriority() + " incident: " + i.getRefNo(),
                i.getTitle() + " (assigned to " + describeAssignee(i) + ")", type, i.getId());
    }

    /** Admins plus whoever is responsible for the incident. */
    private List<User> recipients(Incident i) {
        List<User> list = new ArrayList<>(users.findByRoleAndActiveTrue(Role.ADMIN));
        list.addAll(assigneesOf(i));
        return list;
    }

    private List<User> assigneesOf(Incident i) {
        if (i.getAssignedEngineer() != null) return List.of(i.getAssignedEngineer());
        if (i.getAssignedTeam() != null) return users.findByTeamIdAndRoleAndActiveTrue(i.getAssignedTeam().getId(), Role.ENGINEER);
        return List.of();
    }

    private String describeAssignee(Incident i) {
        if (i.getAssignedTeam() == null) return "Unassigned";
        return i.getAssignedTeam().getName() + (i.getAssignedEngineer() == null ? "" : " / " + i.getAssignedEngineer().getFullName());
    }

    private IncidentAlert newLink(Incident i, Alert a) {
        IncidentAlert l = new IncidentAlert();
        l.setIncident(i);
        l.setAlert(a);
        return l;
    }

    private void saveAssignment(Incident i, Team team, User engineer, User by, String reason) {
        Assignment a = new Assignment();
        a.setIncident(i);
        a.setTeam(team);
        a.setEngineer(engineer);
        a.setAssignedBy(by);
        a.setReason(TimeUtil.cut(reason, 500));
        assignments.save(a);
    }

    private void saveComment(Incident i, User author, String body, CommentType type) {
        Comment c = new Comment();
        c.setIncident(i);
        c.setAuthor(author);
        c.setBody(body);
        c.setType(type);
        comments.save(c);
    }

    void record(Incident i, String action, String oldValue, String newValue, User actor) {
        IncidentHistory h = new IncidentHistory();
        h.setIncident(i);
        h.setAction(action);
        h.setOldValue(TimeUtil.cut(oldValue, 500));
        h.setNewValue(TimeUtil.cut(newValue, 1000));
        h.setActor(actor);
        history.save(h);
    }

    private String nextRef() {
        return String.format("INC-%05d", incidents.nextRefNumber());
    }

    private Incident find(Long id) {
        return incidents.findById(id).orElseThrow(() -> new NotFoundException("Incident not found"));
    }
}
