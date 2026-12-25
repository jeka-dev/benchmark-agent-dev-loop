package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Answers 422 when a value of a JSON request is missing or blank, and 400 when it is invalid otherwise. */
@RestControllerAdvice
public class ValidationErrorHandler {

    @ExceptionHandler
    void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missing = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = missing ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        response.sendError(status.value());
    }
}
