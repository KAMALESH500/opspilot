package com.opspilot.service;

import com.opspilot.dto.AlertDtos.*;
import com.opspilot.dto.CommonDtos.PageResponse;
import com.opspilot.entity.Alert;
import com.opspilot.entity.Incident;
import com.opspilot.entity.IncidentAlert;
import com.opspilot.entity.MonitoredService;
import com.opspilot.enums.AlertCategory;
import com.opspilot.enums.AlertStatus;
import com.opspilot.enums.Severity;
import com.opspilot.exception.BadRequestException;
import com.opspilot.exception.NotFoundException;
import com.opspilot.mapper.EntityMapper;
import com.opspilot.repository.AlertRepository;
import com.opspilot.repository.IncidentAlertRepository;
import com.opspilot.repository.MonitoredServiceRepository;
import com.opspilot.util.HashUtil;
import com.opspilot.util.JsonUtil;
import com.opspilot.util.TimeUtil;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

/** Alert ingestion, validation, duplicate correlation and listing (Modules 3 and 4). */
@Service
public class AlertService {
    private final AlertRepository alerts;
    private final MonitoredServiceRepository services;
    private final IncidentAlertRepository links;
    private final DuplicateDetectionService dedupe;
    private final IncidentService incidentService;
    private final HealthMonitorService health;
    private final AlertSimulator simulator;
    private final EntityMapper mapper;
    private final AuditService audit;
    private final TransactionTemplate tx;

    /** Serialises "find existing incident or create one" so two simultaneous identical alerts cannot create two incidents. */
    private final ReentrantLock ingestLock = new ReentrantLock();

    public AlertService(AlertRepository alerts, MonitoredServiceRepository services, IncidentAlertRepository links,
                        DuplicateDetectionService dedupe, IncidentService incidentService, HealthMonitorService health,
                        AlertSimulator simulator, EntityMapper mapper, AuditService audit, PlatformTransactionManager txManager) {
        this.alerts = alerts;
        this.services = services;
        this.links = links;
        this.dedupe = dedupe;
        this.incidentService = incidentService;
        this.health = health;
        this.simulator = simulator;
        this.mapper = mapper;
        this.audit = audit;
        this.tx = new TransactionTemplate(txManager);
    }

    public AlertIngestResult ingest(AlertRequest request) {
        ingestLock.lock();
        try {
            return tx.execute(status -> doIngest(request));
        } finally {
            ingestLock.unlock();
        }
    }

    private AlertIngestResult doIngest(AlertRequest req) {
        Instant now = Instant.now();
        String externalId = req.externalId() == null ? "" : req.externalId().trim();

        if (!externalId.isEmpty()) {                       // idempotent replay of the same alert id
            Optional<Alert> existing = alerts.findByExternalId(externalId);
            if (existing.isPresent()) {
                Optional<IncidentAlert> link = links.findByAlert_Id(existing.get().getId());
                Long incidentId = link.map(l -> l.getIncident().getId()).orElse(null);
                String ref = link.map(l -> l.getIncident().getRefNo()).orElse(null);
                return new AlertIngestResult(mapper.toDto(existing.get(), incidentId, ref), incidentId, ref, true, false,
                        "Alert " + externalId + " was already received; nothing changed");
            }
        }
        MonitoredService service = services.findByNameIgnoreCase(req.serviceName().trim())
                .orElseThrow(() -> new NotFoundException("Unknown service: " + req.serviceName()));
        if (!service.isActive()) throw new BadRequestException("Service '" + service.getName() + "' is inactive");
        Instant occurredAt = req.timestamp() == null ? now : req.timestamp();
        if (occurredAt.isAfter(now.plus(Duration.ofMinutes(5)))) throw new BadRequestException("Alert timestamp is in the future");

        Alert a = new Alert();
        a.setExternalId(externalId.isEmpty() ? "ALT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase() : externalId);
        a.setService(service);
        a.setCategory(req.category());
        a.setDescription(req.description().trim());
        a.setSeverity(req.severity());
        a.setSourceSystem(req.sourceSystem().trim());
        a.setOccurredAt(occurredAt);
        a.setMetadata(req.metadata() == null || req.metadata().isEmpty() ? null : JsonUtil.toJson(req.metadata()));
        a.setFingerprint(HashUtil.fingerprint(service.getName(), req.category().name(), a.getDescription()));
        a.setStatus(AlertStatus.PROCESSED);
        a = alerts.save(a);

        Optional<Incident> existing = dedupe.findExisting(a.getFingerprint(), now);
        Incident incident;
        boolean duplicate = existing.isPresent();
        if (duplicate) {
            incident = incidentService.correlateAlert(existing.get(), a, now);
        } else {
            incident = incidentService.createFromAlert(a, service, now);
            dedupe.remember(a.getFingerprint(), incident.getId());
        }
        health.applyStatus(service);
        audit.log("ALERT_INGESTED", "Alert", a.getId(), a.getExternalId() + " -> " + incident.getRefNo() + (duplicate ? " (correlated)" : " (new incident)"));
        String message = duplicate
                ? "Duplicate detected: linked to existing incident " + incident.getRefNo() + " (" + incident.getAlertCount() + " alerts)"
                : "New incident " + incident.getRefNo() + " created";
        return new AlertIngestResult(mapper.toDto(a, incident.getId(), incident.getRefNo()), incident.getId(), incident.getRefNo(), duplicate, !duplicate, message);
    }

    public List<AlertIngestResult> simulate(SimulateRequest req) {
        AlertSimulator.Scenario scenario = req.scenario() == null || req.scenario().isBlank() || "RANDOM".equalsIgnoreCase(req.scenario())
                ? simulator.random()
                : simulator.byCode(req.scenario()).orElseThrow(() -> new BadRequestException("Unknown scenario: " + req.scenario()));
        int count = req.count() == null ? 1 : req.count();
        List<AlertIngestResult> results = new ArrayList<>();
        for (int n = 0; n < count; n++) results.add(ingest(simulator.toRequest(scenario)));
        return results;
    }

    public List<ScenarioDto> scenarios() { return simulator.scenarios(); }

    /** Used by the optional background generator. */
    public AlertIngestResult simulateRandom() { return ingest(simulator.toRequest(simulator.random())); }

    @Transactional(readOnly = true)
    public PageResponse<AlertDto> list(String search, Long serviceId, AlertCategory category, Severity severity,
                                       LocalDate from, LocalDate to, int page, int size) {
        Specification<Alert> spec = (root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("description")), like), cb.like(cb.lower(root.get("externalId")), like)));
            }
            if (serviceId != null) p.add(cb.equal(root.get("service").get("id"), serviceId));
            if (category != null) p.add(cb.equal(root.get("category"), category));
            if (severity != null) p.add(cb.equal(root.get("severity"), severity));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.<Instant>get("occurredAt"), TimeUtil.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.<Instant>get("occurredAt"), TimeUtil.endOfDayExclusive(to)));
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<Alert> result = alerts.findAll(spec, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return PageResponse.of(result, result.getContent().stream().map(this::toDto).toList());
    }

    @Transactional(readOnly = true)
    public AlertDto get(Long id) {
        return toDto(alerts.findById(id).orElseThrow(() -> new NotFoundException("Alert not found")));
    }

    private AlertDto toDto(Alert a) {
        Optional<IncidentAlert> link = links.findByAlert_Id(a.getId());
        return mapper.toDto(a, link.map(l -> l.getIncident().getId()).orElse(null), link.map(l -> l.getIncident().getRefNo()).orElse(null));
    }
}
