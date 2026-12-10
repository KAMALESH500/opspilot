package com.opspilot.exception;

import com.opspilot.enums.IncidentStatus;

/** Thrown when the requested lifecycle transition is not allowed (HTTP 409). */
public class InvalidStatusTransitionException extends ConflictException {
    public InvalidStatusTransitionException(IncidentStatus from, IncidentStatus to) {
        super("Invalid status transition: " + from + " -> " + to + ". Allowed next: " + from.allowedNext());
    }
}
