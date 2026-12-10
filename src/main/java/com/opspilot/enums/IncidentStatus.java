package com.opspilot.enums;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Incident lifecycle: NEW -> ASSIGNED -> ACKNOWLEDGED -> IN_PROGRESS -> RESOLVED -> CLOSED.
 * Reopening (RESOLVED/CLOSED -> IN_PROGRESS) is allowed; who may reopen is checked in the service layer.
 */
public enum IncidentStatus {
    NEW, ASSIGNED, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, CLOSED;

    private static final Map<IncidentStatus, Set<IncidentStatus>> ALLOWED = new EnumMap<>(IncidentStatus.class);

    static {
        ALLOWED.put(NEW, EnumSet.of(ASSIGNED));
        ALLOWED.put(ASSIGNED, EnumSet.of(ACKNOWLEDGED));
        ALLOWED.put(ACKNOWLEDGED, EnumSet.of(IN_PROGRESS));
        ALLOWED.put(IN_PROGRESS, EnumSet.of(RESOLVED));
        ALLOWED.put(RESOLVED, EnumSet.of(CLOSED, IN_PROGRESS));
        ALLOWED.put(CLOSED, EnumSet.of(IN_PROGRESS));
    }

    public Set<IncidentStatus> allowedNext() { return EnumSet.copyOf(ALLOWED.get(this)); }

    public boolean canTransitionTo(IncidentStatus next) { return ALLOWED.get(this).contains(next); }

    /** Open = still needs work (not resolved and not closed). */
    public boolean isOpen() { return this != RESOLVED && this != CLOSED; }

    public boolean isReopen(IncidentStatus next) { return (this == RESOLVED || this == CLOSED) && next == IN_PROGRESS; }
}
