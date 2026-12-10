package com.opspilot.dto;

import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

/** Shared response shapes. */
public final class CommonDtos {
    private CommonDtos() { }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PageResponse<T> of(Page<?> page, List<T> content) {
            return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
        }
    }

    public record FieldIssue(String field, String message) { }

    /** The single error format returned by every endpoint. */
    public record ApiError(Instant timestamp, int status, String error, String message, String path, List<FieldIssue> fieldErrors) { }

    public record LabelValue(String label, long value) { }
}
