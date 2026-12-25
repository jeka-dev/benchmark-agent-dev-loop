package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ValidationErrorHandler {

    /** 422 for a missing or blank value, 400 for any other invalid value. */
    @ExceptionHandler
    void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        // sendError keeps the same error body as the other errors of the API
        response.sendError(status.value());
    }
}
