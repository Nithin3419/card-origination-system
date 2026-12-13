package com.example.demo.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Standard error body returned by every failed request:
 * {@code {"status":400,"error":"Bad Request","message":"..."}}.
 */
@Schema(description = "Error body returned for every failed request")
public record ApiError(
        @Schema(description = "HTTP status code", example = "400") int status,
        @Schema(description = "HTTP reason phrase", example = "Bad Request") String error,
        @Schema(description = "What went wrong", example = "creditScore: must be less than or equal to 850") String message) {

    public static ApiError of(HttpStatusCode statusCode, String message) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String reason = status != null ? status.getReasonPhrase() : "Error";
        return new ApiError(statusCode.value(), reason, message);
    }
}