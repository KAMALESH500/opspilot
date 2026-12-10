package com.opspilot.exception;

/** Mapped to an HTTP status by GlobalExceptionHandler. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) { super(message); }
}
