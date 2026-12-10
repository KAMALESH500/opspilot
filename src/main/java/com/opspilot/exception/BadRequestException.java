package com.opspilot.exception;

/** Mapped to an HTTP status by GlobalExceptionHandler. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) { super(message); }
}
