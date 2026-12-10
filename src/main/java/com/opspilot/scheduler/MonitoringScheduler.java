package com.opspilot.scheduler;

import com.opspilot.config.AppProperties;
import com.opspilot.dto.AlertDtos.AlertIngestResult;
import com.opspilot.service.AlertService;
import com.opspilot.service.HealthMonitorService;
import com.opspilot.websocket.RealtimePublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Simulated monitoring: periodic health checks, plus an optional random failure generator (SIMULATION_ENABLED=true). */
@Component
public class MonitoringScheduler {
    private static final Logger log = LoggerFactory.getLogger(MonitoringScheduler.class);
    private final HealthMonitorService health;
    private final AlertService alertService;
    private final RealtimePublisher realtime;
    private final AppProperties props;

    public MonitoringScheduler(HealthMonitorService health, AlertService alertService, RealtimePublisher realtime, AppProperties props) {
        this.health = health;
        this.alertService = alertService;
        this.realtime = realtime;
        this.props = props;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void healthChecks() {
        try {
            health.refreshAll();
            realtime.dashboardRefresh();
        } catch (RuntimeException e) {
            log.error("Health check failed", e);
        }
    }

    @Scheduled(fixedDelayString = "${opspilot.simulation.interval-seconds:90}000", initialDelayString = "45000")
    public void randomAlert() {
        if (!props.simulation().enabled()) return;
        try {
            AlertIngestResult r = alertService.simulateRandom();
            log.info("Simulated alert: {}", r.message());
        } catch (RuntimeException e) {
            log.error("Alert simulation failed", e);
        }
    }
}
