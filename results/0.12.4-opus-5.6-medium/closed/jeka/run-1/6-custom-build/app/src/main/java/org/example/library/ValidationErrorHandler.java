package org.example.library;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Answers 422 when a JSON value is missing or blank, and 400 when it breaks another rule. */
@RestControllerAdvice
class ValidationErrorHandler {

    @ExceptionHandler
    void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean missingValue = e.getFieldErrors().stream()
                .anyMatch(error -> NotBlank.class.getSimpleName().equals(error.getCode()));
        HttpStatus status = missingValue ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST;
        response.sendError(status.value());
    }
}
