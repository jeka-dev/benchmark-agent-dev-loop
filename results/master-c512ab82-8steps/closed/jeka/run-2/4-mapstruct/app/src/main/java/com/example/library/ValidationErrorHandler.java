package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.io.IOException;

/** Answers 422 when a value of the request body is missing or blank, and 400 for the other invalid values. */
@ControllerAdvice
class ValidationErrorHandler {

    @ExceptionHandler
    void handle(MethodArgumentNotValidException exception, HttpServletResponse response) throws IOException {
        boolean missingValue = exception.getFieldErrors().stream()
                .anyMatch(error -> NotBlank.class.getSimpleName().equals(error.getCode()));
        HttpStatus status = missingValue ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        response.sendError(status.value());
    }
}
