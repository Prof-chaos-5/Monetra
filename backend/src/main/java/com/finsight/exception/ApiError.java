package com.finsight.exception;

import java.time.Instant;
import java.util.List;

/**
 * Consistent REST API error response payload.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors) {

    public record FieldErrorDetail(String field, String message) {
    }
}
