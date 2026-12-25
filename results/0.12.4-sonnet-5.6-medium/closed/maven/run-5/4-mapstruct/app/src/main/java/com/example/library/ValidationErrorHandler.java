package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** A missing or blank value is answered with 422, any other invalid value with 400. */
@RestControllerAdvice
public class ValidationErrorHandler {

    @ExceptionHandler
    public void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missing = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = missing ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        // sendError keeps the same error body as every other refused request.
        response.sendError(status.value());
    }
}
