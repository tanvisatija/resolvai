package com.resolveai.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        List<FieldError> fieldErrors,
        String correlationId,
        Map<String, Object> details
) {
    public record FieldError(String field, String message) {}

    public static ApiError of(int status, String code, String message, String correlationId) {
        return new ApiError(Instant.now(), status, code, message, List.of(), correlationId, null);
    }

    public static ApiError of(int status, String code, String message, String correlationId,
                              Map<String, Object> details) {
        return new ApiError(Instant.now(), status, code, message, List.of(), correlationId, details);
    }
}
