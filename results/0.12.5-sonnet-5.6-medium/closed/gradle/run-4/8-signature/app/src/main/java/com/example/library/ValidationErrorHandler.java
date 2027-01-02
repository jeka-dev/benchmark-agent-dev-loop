package com.example.library;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** A missing or blank value is a 422; any other invalid value stays a 400. */
@RestControllerAdvice
class ValidationErrorHandler {

    @ExceptionHandler
    void invalidRequest(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missingOrBlank = e.getFieldErrors().stream()
                .anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = missingOrBlank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        // sendError keeps the same error body as every other refused request.
        response.sendError(status.value());
    }
}
