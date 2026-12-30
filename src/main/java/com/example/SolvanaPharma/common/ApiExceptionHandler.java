package com.example.SolvanaPharma.common;

import com.example.SolvanaPharma.common.ApiError.FieldError;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.List;

/** Turns the exceptions thrown by the controllers into the common error body. */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ApiError> notFound(NotFoundException exception, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler
    ResponseEntity<ApiError> forbidden(AccessDeniedException exception, HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "You are not allowed to access this resource.", request, List.of());
    }

    /** A parameter has the wrong type, for example ?status=FOO. */
    @ExceptionHandler
    ResponseEntity<ApiError> invalidParameter(MethodArgumentTypeMismatchException exception,
                                              HttpServletRequest request) {
        String message = "Invalid value for '" + exception.getName() + "'.";
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message, request,
                List.of(new FieldError(exception.getName(), message)));
    }

    /** The JSON body cannot be read, for example "type": "FOO". */
    @ExceptionHandler
    ResponseEntity<ApiError> unreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                "The request body is missing or invalid.", request, List.of());
    }

    @ExceptionHandler
    ResponseEntity<ApiError> invalidFields(ValidationException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                exception.getMessage(), request, exception.getFieldErrors());
    }

    @ExceptionHandler
    ResponseEntity<ApiError> conflict(ConflictException exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, exception.getCode(), exception.getMessage(), request, List.of());
    }

    @ExceptionHandler
    ResponseEntity<ApiError> brokenRule(BusinessRuleException exception, HttpServletRequest request) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, exception.getCode(), exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(PersistenceException.class)
    ResponseEntity<ApiError> databaseFailure(HttpServletRequest request) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "DATABASE_ERROR",
                "Could not complete the database operation.", request, List.of());
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String code, String message,
                                           HttpServletRequest request, List<FieldError> fieldErrors) {
        var body = new ApiError(LocalDateTime.now(), status.value(), status.getReasonPhrase(),
                code, message, request.getRequestURI(), fieldErrors);
        return ResponseEntity.status(status).body(body);
    }
}
