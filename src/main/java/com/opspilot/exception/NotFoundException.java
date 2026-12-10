package com.opspilot.exception;

/** Mapped to an HTTP status by GlobalExceptionHandler. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
