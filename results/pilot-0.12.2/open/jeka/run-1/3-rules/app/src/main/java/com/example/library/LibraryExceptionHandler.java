package com.example.library;

import java.util.stream.Collectors;

import jakarta.validation.constraints.NotBlank;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps errors to HTTP. Missing or blank values are mapped to 422, and any other invalid request to 400.
 * Takes precedence over the handler of Spring Boot, which maps all the validation errors to 400.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class LibraryExceptionHandler {

    @ExceptionHandler
    ProblemDetail handle(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handle(MethodArgumentNotValidException e) {
        String blankFields = e.getFieldErrors().stream()
                .filter(error -> NotBlank.class.getSimpleName().equals(error.getCode()))
                .map(FieldError::getField)
                .sorted()
                .collect(Collectors.joining(", "));
        return blankFields.isEmpty() ? e.getBody() : unprocessable("Missing or blank: " + blankFields);
    }

    @ExceptionHandler
    ProblemDetail handle(MissingValueException e) {
        return unprocessable(e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handle(InvalidCsvException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail handle(ConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** A concurrent request borrowed the same book, or returned the same loan, first. */
    @ExceptionHandler
    ProblemDetail handle(OptimisticLockingFailureException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Modified by a concurrent request");
    }

    private static ProblemDetail unprocessable(String detail) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, detail);
    }

}
