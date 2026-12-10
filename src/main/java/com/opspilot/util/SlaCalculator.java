package com.opspilot.util;

import com.opspilot.entity.Incident;
import com.opspilot.enums.SlaState;

import java.time.Duration;
import java.time.Instant;

/** Pure SLA maths (no database access) so it is trivial to unit-test. */
public final class SlaCalculator {

    /** An incident is "at risk" when less than this fraction of the active SLA window is left. */
    public static final double AT_RISK_FRACTION = 0.25;

    private SlaCalculator() { }

    /** Seconds until the deadline (negative when overdue); null when there is no deadline. */
    public static Long remainingSeconds(Instant due, Instant now) {
        return due == null ? null : Duration.between(now, due).getSeconds();
    }

    /**
     * The "active" deadline: the response deadline until the incident is acknowledged,
     * the resolution deadline afterwards, nothing once it is resolved/closed.
     */
    public static Instant activeDeadline(Incident i) {
        if (!i.getStatus().isOpen()) return null;
        return i.getRespondedAt() == null ? i.getResponseDueAt() : i.getResolutionDueAt();
    }

    public static SlaState state(Incident i, Instant now) {
        if (i.getResponseDueAt() == null && i.getResolutionDueAt() == null) return SlaState.NO_POLICY;
        if (i.isResponseBreached() || i.isResolutionBreached()) return SlaState.BREACHED;
        if (!i.getStatus().isOpen()) return SlaState.MET;
        Instant due = activeDeadline(i);
        if (due == null) return SlaState.NO_POLICY;
        long remaining = Duration.between(now, due).getSeconds();
        if (remaining <= 0) return SlaState.BREACHED;
        long total = Math.max(1, Duration.between(i.getCreatedAt(), due).getSeconds());
        return remaining < total * AT_RISK_FRACTION ? SlaState.AT_RISK : SlaState.ON_TRACK;
    }
}
