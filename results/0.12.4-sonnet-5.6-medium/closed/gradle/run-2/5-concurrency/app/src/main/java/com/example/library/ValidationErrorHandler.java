package com.example.library;

import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Answers 422 when a value is missing or blank. Other invalid requests keep their status, usually 400. */
@RestControllerAdvice
class ValidationErrorHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean blank = exception.getFieldErrors().stream()
                .anyMatch(error -> NotBlank.class.getSimpleName().equals(error.getCode()));
        HttpStatusCode actual = blank ? HttpStatus.UNPROCESSABLE_CONTENT : status;
        if (blank) {
            exception.getBody().setStatus(HttpStatus.UNPROCESSABLE_CONTENT);
            exception.getBody().setTitle(HttpStatus.UNPROCESSABLE_CONTENT.getReasonPhrase());
        }
        return super.handleMethodArgumentNotValid(exception, headers, actual, request);
    }
}
