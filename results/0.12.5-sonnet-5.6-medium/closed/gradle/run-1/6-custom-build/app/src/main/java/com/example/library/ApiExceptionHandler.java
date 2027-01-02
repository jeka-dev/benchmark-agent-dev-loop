package com.example.library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** A missing or blank value is 422. Other validation failures, such as an overlong value, stay 400. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean missingOrBlank = ex.getFieldErrors().stream()
                .anyMatch(error -> "NotBlank".equals(error.getCode()));
        if (!missingOrBlank) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        var problem = ex.getBody();
        problem.setStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        problem.setTitle(HttpStatus.UNPROCESSABLE_CONTENT.getReasonPhrase());
        problem.setDetail("A required value is missing or blank");
        return handleExceptionInternal(ex, problem, headers, HttpStatus.UNPROCESSABLE_CONTENT, request);
    }
}
