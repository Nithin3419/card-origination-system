package com.example.demo.exception;

import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception into the same JSON shape ({@link ApiError}).
 *
 * <p>Extends {@link ResponseEntityExceptionHandler} so Spring's own web exceptions (405, 415,
 * unknown URL, bad path variable type, ...) keep their correct 4xx status instead of falling into
 * the catch-all 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String UNEXPECTED_ERROR_MESSAGE = "An unexpected error occurred. Please try again later.";

    // ---------------------------------------------------------------- business exceptions

    @ExceptionHandler(DuplicateApplicationException.class)
    public ResponseEntity<ApiError> handleDuplicateApplication(DuplicateApplicationException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(CardAlreadyActiveException.class)
    public ResponseEntity<ApiError> handleCardAlreadyActive(CardAlreadyActiveException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(CardNotFoundException.class)
    public ResponseEntity<ApiError> handleCardNotFound(CardNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // ---------------------------------------------------------------- validation

    /** Request-body validation: {@code @Valid} on a DTO failed. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = Stream.concat(
                        ex.getBindingResult().getFieldErrors().stream().map(GlobalExceptionHandler::describeError),
                        ex.getBindingResult().getGlobalErrors().stream().map(GlobalExceptionHandler::describeError))
                .sorted()
                .collect(Collectors.joining("; "));
        return respond(HttpStatus.BAD_REQUEST, headers, message);
    }

    /** Validation of {@code @RequestParam} / {@code @PathVariable} constraints. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = describeParameterErrors(ex);
        return respond(HttpStatus.BAD_REQUEST, headers, message);
    }

    /** Bean-validation failures raised outside Spring MVC binding (e.g. inside a {@code @Validated} service). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /** Bad JSON, missing body, or a value that cannot be converted (e.g. text in a number field). */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Jackson's own message can expose internal class names, so a fixed message is returned instead.
        return respond(HttpStatus.BAD_REQUEST, headers, "Malformed or missing JSON request body");
    }

    // ---------------------------------------------------------------- everything else

    /** Spring's own web exceptions (405, 415, unknown URL, ...) are rendered in the same JSON shape. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            log.error("Server error while handling request", ex);
            return new ResponseEntity<>(ApiError.of(statusCode, UNEXPECTED_ERROR_MESSAGE), headers, statusCode);
        }
        String message = null;
        if (body instanceof ProblemDetail problemDetail) {
            message = problemDetail.getDetail();
        } else if (ex instanceof ErrorResponse errorResponse) {
            message = errorResponse.getBody().getDetail();
        }
        if (message == null) {
            message = HttpStatus.valueOf(statusCode.value()).getReasonPhrase();
        }
        return new ResponseEntity<>(ApiError.of(statusCode, message), headers, statusCode);
    }

    /** Last resort: anything unexpected becomes a 500 without leaking internals. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE);
    }

    // ---------------------------------------------------------------- helpers

    private static ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiError.of(status, message));
    }

    private static ResponseEntity<Object> respond(HttpStatus status, HttpHeaders headers, String message) {
        return new ResponseEntity<>(ApiError.of(status, message), headers, status);
    }

    private static String describeError(ObjectError error) {
        String name = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        String message = error.getDefaultMessage();
        if (message != null && message.regionMatches(true, 0, name, 0, name.length())) {
            return message; // the message already names the field, e.g. "creditScore must be at least 300"
        }
        return name + ": " + message;
    }

    private static String describeParameterErrors(MethodValidationResult result) {
        return result.getParameterValidationResults().stream()
                .flatMap(parameter -> parameter.getResolvableErrors().stream()
                        .map(error -> parameterName(parameter.getMethodParameter().getParameterName(), error)
                                + ": " + error.getDefaultMessage()))
                .sorted()
                .collect(Collectors.joining("; "));
    }

    private static String parameterName(String parameterName, MessageSourceResolvable error) {
        if (error instanceof FieldError fieldError) {
            return fieldError.getField();
        }
        return parameterName != null ? parameterName : "request";
    }
}