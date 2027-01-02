package com.example.library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Answers 422 when a value is missing or blank; other invalid requests keep their default 400. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean blank = ex.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        if (!blank) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(unprocessable, "A required value is missing or blank.");
        return handleExceptionInternal(ex, body, headers, unprocessable, request);
    }
}
