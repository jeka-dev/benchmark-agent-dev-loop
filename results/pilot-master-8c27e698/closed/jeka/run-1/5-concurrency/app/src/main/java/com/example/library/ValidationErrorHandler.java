package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

/** Answers 422 when a mandatory value of a JSON body is missing or blank, 400 when it is invalid otherwise. */
@RestControllerAdvice
class ValidationErrorHandler {

    @ExceptionHandler
    void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missingValue = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatus status = missingValue ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        response.sendError(status.value());
    }

}
