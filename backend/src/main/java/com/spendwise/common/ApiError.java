package com.spendwise.common;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
    Instant timestamp,
    int status,
    String error,
    String code,
    String message,
    String path,
    String traceId,
    List<FieldErrorDetail> fieldErrors
) {
    public static ApiError of(
        int status,
        String error,
        String code,
        String message,
        String path,
        String traceId
    ) {
        return new ApiError(Instant.now(), status, error, code, message, path, traceId, null);
    }

    public static ApiError validation(
        int status,
        String error,
        String code,
        String message,
        String path,
        String traceId,
        List<FieldErrorDetail> fieldErrors
    ) {
        return new ApiError(Instant.now(), status, error, code, message, path, traceId, fieldErrors);
    }
}
