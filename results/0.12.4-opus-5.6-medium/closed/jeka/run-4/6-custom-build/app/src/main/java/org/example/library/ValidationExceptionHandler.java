package org.example.library;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

/** Answers 422 when a value is missing or blank, and 400 for the other validation errors. */
@RestControllerAdvice
class ValidationExceptionHandler {

    private static final String NOT_BLANK = NotBlank.class.getSimpleName();

    @ExceptionHandler
    void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missingValue = e.getFieldErrors().stream().anyMatch(error -> NOT_BLANK.equals(error.getCode()));
        HttpStatus status = missingValue ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        response.sendError(status.value());
    }
}
