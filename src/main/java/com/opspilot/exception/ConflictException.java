package com.opspilot.exception;

/** Mapped to an HTTP status by GlobalExceptionHandler. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
