package com.opspilot.service;

import com.opspilot.entity.Incident;
import com.opspilot.entity.MonitoredService;
import com.opspilot.enums.HealthStatus;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Severity;
import com.opspilot.repository.IncidentRepository;
import com.opspilot.repository.MonitoredServiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Simulated monitoring (Module 2). A service's health is derived from its open incidents:
 * DOWN when a P1 or CRITICAL-severity incident is open, DEGRADED for any other open incident, otherwise HEALTHY.
 * The scheduler also refreshes "last health check" and lets the availability percentage drift accordingly.
 */
@Service
public class HealthMonitorService {
    private final MonitoredServiceRepository services;
    private final IncidentRepository incidents;

    public HealthMonitorService(MonitoredServiceRepository services, IncidentRepository incidents) {
        this.services = services;
        this.incidents = incidents;
    }

    HealthStatus deriveStatus(List<Incident> openIncidents) {
        if (openIncidents.isEmpty()) return HealthStatus.HEALTHY;
        boolean down = openIncidents.stream().anyMatch(i -> i.getPriority() == Priority.P1 || i.getSeverity() == Severity.CRITICAL);
        return down ? HealthStatus.DOWN : HealthStatus.DEGRADED;
    }

    /** Updates only the status (called right after alerts/incident status changes). */
    @Transactional
    public void applyStatus(MonitoredService s) {
        s.setHealthStatus(deriveStatus(incidents.findByService_IdAndStatusNotIn(s.getId(), Incident.DONE_STATUSES)));
        services.save(s);
    }

    /** Full monitoring tick for every active service. */
    @Transactional
    public void refreshAll() {
        Instant now = Instant.now();
        for (MonitoredService s : services.findAll()) {
            if (!s.isActive()) continue;
            HealthStatus status = deriveStatus(incidents.findByService_IdAndStatusNotIn(s.getId(), Incident.DONE_STATUSES));
            double a = s.getAvailabilityPct();
            a = switch (status) {
                case HEALTHY -> Math.min(99.99, a + 0.01);
                case DEGRADED -> Math.max(90.0, a - 0.05);
                case DOWN -> Math.max(85.0, a - 0.30);
            };
            s.setHealthStatus(status);
            s.setAvailabilityPct(Math.round(a * 100.0) / 100.0);
            s.setLastCheckAt(now);
            services.save(s);
        }
    }
}
