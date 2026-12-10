package com.opspilot.config;

import com.opspilot.dto.AlertDtos.ScenarioDto;
import com.opspilot.entity.*;
import com.opspilot.enums.*;
import com.opspilot.repository.*;
import com.opspilot.service.AlertSimulator;
import com.opspilot.service.AuditService;
import com.opspilot.service.HealthMonitorService;
import com.opspilot.service.PriorityClassificationEngine;
import com.opspilot.service.SlaService;
import com.opspilot.util.HashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Creates demo users (BCrypt-hashed) and realistic demo incidents on the first start, when the users table is empty.
 * Reference data (teams, services, SLA policies, rules) comes from Flyway migration V2.
 * Disable with SEED_ENABLED=false.
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String ADMIN_PASSWORD = "Admin@123";
    static final String ENGINEER_PASSWORD = "Engineer@123";
    static final String VIEWER_PASSWORD = "Viewer@123";

    private final AppProperties props;
    private final UserRepository users;
    private final TeamRepository teams;
    private final MonitoredServiceRepository services;
    private final IncidentRepository incidents;
    private final IncidentAlertRepository links;
    private final AlertRepository alerts;
    private final IncidentHistoryRepository history;
    private final CommentRepository comments;
    private final NotificationRepository notifications;
    private final ClassificationRuleRepository ruleRepo;
    private final PriorityClassificationEngine classifier;
    private final SlaService sla;
    private final HealthMonitorService health;
    private final AlertSimulator simulator;
    private final AuditService audit;
    private final PasswordEncoder encoder;
    private final TransactionTemplate tx;

    public DemoDataSeeder(AppProperties props, UserRepository users, TeamRepository teams, MonitoredServiceRepository services,
                          IncidentRepository incidents, IncidentAlertRepository links, AlertRepository alerts,
                          IncidentHistoryRepository history, CommentRepository comments, NotificationRepository notifications,
                          ClassificationRuleRepository ruleRepo, PriorityClassificationEngine classifier, SlaService sla,
                          HealthMonitorService health, AlertSimulator simulator, AuditService audit, PasswordEncoder encoder,
                          PlatformTransactionManager txManager) {
        this.props = props;
        this.users = users;
        this.teams = teams;
        this.services = services;
        this.incidents = incidents;
        this.links = links;
        this.alerts = alerts;
        this.history = history;
        this.comments = comments;
        this.notifications = notifications;
        this.ruleRepo = ruleRepo;
        this.classifier = classifier;
        this.sla = sla;
        this.health = health;
        this.simulator = simulator;
        this.audit = audit;
        this.encoder = encoder;
        this.tx = new TransactionTemplate(txManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.seed().enabled() || users.count() > 0) return;
        tx.executeWithoutResult(status -> seed());
        log.info("Demo data created. Sign in with admin / {}  engineer / {}  viewer / {}", ADMIN_PASSWORD, ENGINEER_PASSWORD, VIEWER_PASSWORD);
    }

    private void seed() {
        Map<AlertCategory, Team> teamByCategory = new EnumMap<>(AlertCategory.class);
        for (Team t : teams.findAll()) teamByCategory.putIfAbsent(t.getSpecialization(), t);

        createUser("admin", "Asha Verma", "admin@opspilot.local", Role.ADMIN, null, ADMIN_PASSWORD);
        createUser("viewer", "Vivek Rao", "viewer@opspilot.local", Role.VIEWER, null, VIEWER_PASSWORD);
        createUser("engineer", "Eshan Kapoor", "engineer@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.API), ENGINEER_PASSWORD);
        createUser("priya.dba", "Priya Nair", "priya@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.DATABASE), ENGINEER_PASSWORD);
        createUser("rahul.net", "Rahul Mehta", "rahul@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.NETWORK), ENGINEER_PASSWORD);
        createUser("sneha.app", "Sneha Iyer", "sneha@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.APPLICATION), ENGINEER_PASSWORD);
        createUser("arjun.sec", "Arjun Das", "arjun@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.SECURITY), ENGINEER_PASSWORD);
        createUser("vikram.api", "Vikram Singh", "vikram@opspilot.local", Role.ENGINEER, teamByCategory.get(AlertCategory.API), ENGINEER_PASSWORD);

        List<ScenarioDto> scenarios = simulator.scenarios();
        Map<String, MonitoredService> serviceByName = new HashMap<>();
        for (MonitoredService s : services.findAll()) serviceByName.put(s.getName(), s);
        List<ClassificationRule> rules = ruleRepo.findByActiveTrueOrderByRuleOrderAsc();
        Random rnd = new Random(42);
        Instant now = Instant.now();

        // 24 historical incidents spread over the last 14 days (resolved or closed)
        for (int n = 0; n < 24; n++) {
            ScenarioDto sc = scenarios.get(n % scenarios.size());
            Instant created = now.minus(Duration.ofMinutes(180 + rnd.nextInt(14 * 24 * 60 - 180)));
            IncidentStatus status = n % 3 == 0 ? IncidentStatus.RESOLVED : IncidentStatus.CLOSED;
            seedIncident(sc, serviceByName.get(sc.serviceName()), created, status, rnd, rules, teamByCategory);
        }
        // Open incidents in different lifecycle stages / SLA situations
        seedIncident(scenarios.get(0), serviceByName.get(scenarios.get(0).serviceName()), now.minus(Duration.ofMinutes(4)), IncidentStatus.ASSIGNED, rnd, rules, teamByCategory);
        seedIncident(scenarios.get(1), serviceByName.get(scenarios.get(1).serviceName()), now.minus(Duration.ofMinutes(25)), IncidentStatus.IN_PROGRESS, rnd, rules, teamByCategory);
        seedIncident(scenarios.get(3), serviceByName.get(scenarios.get(3).serviceName()), now.minus(Duration.ofMinutes(50)), IncidentStatus.ACKNOWLEDGED, rnd, rules, teamByCategory);
        seedIncident(scenarios.get(5), serviceByName.get(scenarios.get(5).serviceName()), now.minus(Duration.ofHours(5)), IncidentStatus.IN_PROGRESS, rnd, rules, teamByCategory);
        seedIncident(scenarios.get(4), serviceByName.get(scenarios.get(4).serviceName()), now.minus(Duration.ofMinutes(130)), IncidentStatus.ASSIGNED, rnd, rules, teamByCategory);

        for (MonitoredService s : services.findAll()) health.applyStatus(s);
        for (User u : users.findAll()) {
            Notification n = new Notification();
            n.setUser(u);
            n.setTitle("Welcome to OpsPilot");
            n.setMessage("Demo data has been loaded. Use the Alerts page to simulate failures and watch incidents form in real time.");
            n.setType(NotificationType.INFO);
            notifications.save(n);
        }
        audit.logAs(null, "SYSTEM_SEEDED", "System", null, "Demo users and incidents created on first start");
    }

    private User createUser(String username, String fullName, String email, Role role, Team team, String password) {
        User u = new User();
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(email);
        u.setRole(role);
        u.setTeam(team);
        u.setPasswordHash(encoder.encode(password));
        return users.save(u);
    }

    private void seedIncident(ScenarioDto sc, MonitoredService svc, Instant created, IncidentStatus status, Random rnd,
                              List<ClassificationRule> rules, Map<AlertCategory, Team> teamByCategory) {
        Incident i = new Incident();
        i.setRefNo(String.format("INC-%05d", incidents.nextRefNumber()));
        i.setTitle(svc.getName() + ": " + sc.description());
        i.setDescription(sc.description() + "\n\nFirst reported by: Seed Monitor");
        i.setService(svc);
        i.setCategory(sc.category());
        i.setSeverity(sc.severity());
        boolean impact = svc.isCustomerFacing() && sc.severity().getWeight() >= Severity.HIGH.getWeight();
        i.setCustomerImpact(impact);
        i.setFingerprint(HashUtil.fingerprint(svc.getName(), sc.category().name(), sc.description()));
        int alertCount = 1 + rnd.nextInt(4);
        i.setAlertCount(alertCount);
        i.setCreatedAt(created);
        i.setLastAlertAt(created.plusSeconds(120L * (alertCount - 1)));
        i.setPriority(classifier.classify(new PriorityClassificationEngine.Input(sc.severity(), svc.getCriticality(), impact, 1), rules).priority());
        sla.applyDeadlines(i);

        Team team = teamByCategory.get(sc.category());
        User engineer = users.findByTeamIdAndRoleAndActiveTrue(team.getId(), Role.ENGINEER).stream().findFirst().orElse(null);
        i.setAssignedTeam(team);
        i.setAssignedEngineer(engineer);
        i.setStatus(status);

        Instant responded = created.plusSeconds(60 + rnd.nextInt(18 * 60));
        int resolveMinutes = switch (i.getPriority()) {
            case P1 -> 20 + rnd.nextInt(80);
            case P2 -> 60 + rnd.nextInt(300);
            case P3 -> 120 + rnd.nextInt(500);
            case P4 -> 300 + rnd.nextInt(1200);
        };
        Instant resolved = created.plus(Duration.ofMinutes(resolveMinutes));
        if (resolved.isBefore(responded)) resolved = responded.plusSeconds(300);
        boolean wasAcknowledged = status != IncidentStatus.ASSIGNED;
        boolean done = !status.isOpen();
        if (wasAcknowledged) i.setRespondedAt(responded);
        if (done) {
            i.setResolvedAt(resolved);
            i.setRootCause("Root cause identified during investigation: " + sc.label().toLowerCase() + " caused by a recent configuration change.");
            i.setResolutionNotes("Applied fix and verified service health; monitoring confirmed recovery.");
            if (status == IncidentStatus.CLOSED) i.setClosedAt(resolved.plus(Duration.ofMinutes(30)));
        }
        i.setResponseBreached(i.getRespondedAt() != null && i.getResponseDueAt() != null && i.getRespondedAt().isAfter(i.getResponseDueAt()));
        i.setResolutionBreached(done && i.getResolutionDueAt() != null && i.getResolvedAt().isAfter(i.getResolutionDueAt()));
        Instant last = done ? (status == IncidentStatus.CLOSED ? i.getClosedAt() : resolved) : wasAcknowledged ? responded : created;
        i.setUpdatedAt(last);
        i = incidents.save(i);

        for (int k = 0; k < alertCount; k++) {
            Alert a = new Alert();
            a.setExternalId("SEED-" + i.getRefNo() + "-" + k);
            a.setService(svc);
            a.setCategory(sc.category());
            a.setDescription(sc.description());
            a.setSeverity(sc.severity());
            a.setSourceSystem("Seed Monitor");
            a.setOccurredAt(created.plusSeconds(120L * k));
            a.setFingerprint(i.getFingerprint());
            a.setStatus(AlertStatus.PROCESSED);
            a = alerts.save(a);
            IncidentAlert l = new IncidentAlert();
            l.setIncident(i);
            l.setAlert(a);
            l.setLinkedAt(a.getOccurredAt());
            links.save(l);
        }
        hist(i, "INCIDENT_CREATED", null, "Created from alert SEED-" + i.getRefNo() + "-0", created);
        hist(i, "STATUS_CHANGED", "NEW", "ASSIGNED", created.plusSeconds(2));
        if (wasAcknowledged) {
            hist(i, "STATUS_CHANGED", "ASSIGNED", "ACKNOWLEDGED", responded);
            if (status != IncidentStatus.ACKNOWLEDGED) hist(i, "STATUS_CHANGED", "ACKNOWLEDGED", "IN_PROGRESS", responded.plusSeconds(120));
        }
        if (done) {
            hist(i, "STATUS_CHANGED", "IN_PROGRESS", "RESOLVED", resolved);
            if (status == IncidentStatus.CLOSED) hist(i, "STATUS_CHANGED", "RESOLVED", "CLOSED", i.getClosedAt());
            if (engineer != null) {
                Comment c = new Comment();
                c.setIncident(i);
                c.setAuthor(engineer);
                c.setBody(i.getRootCause());
                c.setType(CommentType.ROOT_CAUSE);
                c.setCreatedAt(resolved.minusSeconds(60));
                comments.save(c);
            }
        }
    }

    private void hist(Incident i, String action, String oldV, String newV, Instant at) {
        IncidentHistory h = new IncidentHistory();
        h.setIncident(i);
        h.setAction(action);
        h.setOldValue(oldV);
        h.setNewValue(newV);
        h.setCreatedAt(at);
        history.save(h);
    }
}
