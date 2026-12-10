package com.opspilot.scheduler;

import com.opspilot.service.SlaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Periodically checks open incidents for SLA breaches and escalates overdue critical incidents. */
@Component
public class SlaEscalationScheduler {
    private static final Logger log = LoggerFactory.getLogger(SlaEscalationScheduler.class);
    private final SlaService slaService;

    public SlaEscalationScheduler(SlaService slaService) { this.slaService = slaService; }

    @Scheduled(fixedDelayString = "${opspilot.sla.check-interval-seconds:30}000", initialDelayString = "20000")
    public void run() {
        try {
            int changed = slaService.checkBreaches(Instant.now());
            if (changed > 0) log.info("SLA check: {} incident(s) breached or escalated", changed);
        } catch (RuntimeException e) {
            log.error("SLA check failed", e);
        }
    }
}
