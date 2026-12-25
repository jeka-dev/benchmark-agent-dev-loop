package com.example.library;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ValidationErrorHandler {

    /** A missing or blank value is 422; any other invalid value stays 400. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    void handle(MethodArgumentNotValidException exception, HttpServletResponse response) throws IOException {
        boolean blank = exception.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        // sendError keeps the same error body as the other refusals.
        response.sendError(status.value());
    }
}
