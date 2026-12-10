package com.opspilot.util;

import com.opspilot.entity.Incident;
import com.opspilot.enums.IncidentStatus;
import com.opspilot.enums.SlaState;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SlaCalculatorTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

    private Incident incident(IncidentStatus status, Instant created, Instant responseDue, Instant resolutionDue) {
        Incident i = new Incident();
        i.setStatus(status);
        i.setCreatedAt(created);
        i.setResponseDueAt(responseDue);
        i.setResolutionDueAt(resolutionDue);
        return i;
    }

    @Test
    void noDeadlinesMeansNoPolicy() {
        assertEquals(SlaState.NO_POLICY, SlaCalculator.state(incident(IncidentStatus.NEW, NOW, null, null), NOW));
    }

    @Test
    void plentyOfTimeLeftIsOnTrack() {
        Incident i = incident(IncidentStatus.NEW, NOW.minus(Duration.ofMinutes(1)), NOW.plus(Duration.ofMinutes(9)), NOW.plus(Duration.ofHours(1)));
        assertEquals(SlaState.ON_TRACK, SlaCalculator.state(i, NOW));
    }

    @Test
    void lessThanAQuarterLeftIsAtRisk() {
        Incident i = incident(IncidentStatus.NEW, NOW.minus(Duration.ofMinutes(9)), NOW.plus(Duration.ofMinutes(1)), NOW.plus(Duration.ofHours(1)));
        assertEquals(SlaState.AT_RISK, SlaCalculator.state(i, NOW));
    }

    @Test
    void pastTheActiveDeadlineIsBreached() {
        Incident i = incident(IncidentStatus.NEW, NOW.minus(Duration.ofMinutes(20)), NOW.minus(Duration.ofMinutes(5)), NOW.plus(Duration.ofHours(1)));
        assertEquals(SlaState.BREACHED, SlaCalculator.state(i, NOW));
    }

    @Test
    void breachFlagWinsEvenWhenResolved() {
        Incident i = incident(IncidentStatus.RESOLVED, NOW.minus(Duration.ofHours(3)), NOW.minus(Duration.ofHours(2)), NOW.minus(Duration.ofHours(1)));
        i.setResolutionBreached(true);
        assertEquals(SlaState.BREACHED, SlaCalculator.state(i, NOW));
    }

    @Test
    void resolvedWithoutBreachIsMet() {
        Incident i = incident(IncidentStatus.CLOSED, NOW.minus(Duration.ofHours(3)), NOW.minus(Duration.ofHours(2)), NOW.minus(Duration.ofHours(1)));
        assertEquals(SlaState.MET, SlaCalculator.state(i, NOW));
    }

    @Test
    void afterResponseTheResolutionDeadlineIsActive() {
        Incident i = incident(IncidentStatus.IN_PROGRESS, NOW.minus(Duration.ofMinutes(10)), NOW.minus(Duration.ofMinutes(5)), NOW.plus(Duration.ofHours(1)));
        i.setRespondedAt(NOW.minus(Duration.ofMinutes(8)));
        assertSame(i.getResolutionDueAt(), SlaCalculator.activeDeadline(i));
        assertEquals(SlaState.ON_TRACK, SlaCalculator.state(i, NOW));
    }

    @Test
    void remainingSecondsIsNegativeWhenOverdueAndNullWithoutDeadline() {
        assertEquals(-60L, SlaCalculator.remainingSeconds(NOW.minusSeconds(60), NOW));
        assertNull(SlaCalculator.remainingSeconds(null, NOW));
    }
}
