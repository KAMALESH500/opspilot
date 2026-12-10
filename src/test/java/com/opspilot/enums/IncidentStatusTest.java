package com.opspilot.enums;

import org.junit.jupiter.api.Test;

import static com.opspilot.enums.IncidentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class IncidentStatusTest {

    @Test
    void happyPathIsAllowedStepByStep() {
        assertTrue(NEW.canTransitionTo(ASSIGNED));
        assertTrue(ASSIGNED.canTransitionTo(ACKNOWLEDGED));
        assertTrue(ACKNOWLEDGED.canTransitionTo(IN_PROGRESS));
        assertTrue(IN_PROGRESS.canTransitionTo(RESOLVED));
        assertTrue(RESOLVED.canTransitionTo(CLOSED));
    }

    @Test
    void stepsCannotBeSkipped() {
        assertFalse(NEW.canTransitionTo(RESOLVED));
        assertFalse(NEW.canTransitionTo(CLOSED));
        assertFalse(ASSIGNED.canTransitionTo(IN_PROGRESS));
        assertFalse(IN_PROGRESS.canTransitionTo(CLOSED));
    }

    @Test
    void cannotGoBackwardsExceptReopen() {
        assertFalse(IN_PROGRESS.canTransitionTo(ASSIGNED));
        assertFalse(RESOLVED.canTransitionTo(NEW));
        assertTrue(RESOLVED.canTransitionTo(IN_PROGRESS));
        assertTrue(CLOSED.canTransitionTo(IN_PROGRESS));
    }

    @Test
    void reopenIsDetected() {
        assertTrue(RESOLVED.isReopen(IN_PROGRESS));
        assertTrue(CLOSED.isReopen(IN_PROGRESS));
        assertFalse(ACKNOWLEDGED.isReopen(IN_PROGRESS));
    }

    @Test
    void openMeansNotResolvedOrClosed() {
        assertTrue(NEW.isOpen());
        assertTrue(IN_PROGRESS.isOpen());
        assertFalse(RESOLVED.isOpen());
        assertFalse(CLOSED.isOpen());
    }

    @Test
    void allowedNextReturnsADefensiveCopy() {
        var next = NEW.allowedNext();
        next.clear();
        assertTrue(NEW.canTransitionTo(ASSIGNED));
    }
}
