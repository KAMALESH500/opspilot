package com.opspilot.service;

import com.opspilot.config.AppProperties;
import com.opspilot.entity.Incident;
import com.opspilot.repository.IncidentRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Duplicate alert detection (Module 4).
 *
 * An alert's fingerprint = SHA-256(service + category + normalized description). If an OPEN incident with the same
 * fingerprint received an alert within the configured window, the new alert is linked to it instead of creating a
 * new incident.
 *
 * Lookup order: (1) in-memory HashMap fingerprint -> incident id (O(1)), (2) PostgreSQL index on
 * (fingerprint, last_alert_at) as the source of truth, e.g. after a restart or for another application instance.
 */
@Service
public class DuplicateDetectionService {
    private final Map<String, Long> openIncidentByFingerprint = new ConcurrentHashMap<>();
    private final IncidentRepository incidents;
    private final AppProperties props;

    public DuplicateDetectionService(IncidentRepository incidents, AppProperties props) {
        this.incidents = incidents;
        this.props = props;
    }

    public Duration window() { return Duration.ofMinutes(props.duplicate().windowMinutes()); }

    public Optional<Incident> findExisting(String fingerprint, Instant now) {
        Instant since = now.minus(window());
        Long cachedId = openIncidentByFingerprint.get(fingerprint);
        if (cachedId != null) {
            Optional<Incident> cached = incidents.findById(cachedId);
            if (cached.isPresent() && cached.get().getStatus().isOpen() && !cached.get().getLastAlertAt().isBefore(since)) {
                return cached;
            }
            openIncidentByFingerprint.remove(fingerprint, cachedId);   // stale entry
        }
        Optional<Incident> fromDb = incidents
                .findFirstByFingerprintAndStatusNotInAndLastAlertAtGreaterThanEqualOrderByLastAlertAtDesc(fingerprint, Incident.DONE_STATUSES, since);
        fromDb.ifPresent(i -> openIncidentByFingerprint.put(fingerprint, i.getId()));
        return fromDb;
    }

    public void remember(String fingerprint, Long incidentId) {
        if (fingerprint != null && incidentId != null) openIncidentByFingerprint.put(fingerprint, incidentId);
    }

    public void forget(String fingerprint) {
        if (fingerprint != null) openIncidentByFingerprint.remove(fingerprint);
    }

    public int indexSize() { return openIncidentByFingerprint.size(); }

    /** Rebuilds the in-memory index from the database after a restart. */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        for (Incident i : incidents.findByStatusNotIn(Incident.DONE_STATUSES)) remember(i.getFingerprint(), i.getId());
    }
}
