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

    /** A missing or blank value is a 422. Other invalid values, such as overlong ones, stay a 400. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean blank = ex.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        HttpStatusCode actual = blank ? HttpStatus.UNPROCESSABLE_CONTENT : status;
        ex.getBody().setStatus(actual.value());
        // The title was set for the original status.
        ex.getBody().setTitle(HttpStatus.valueOf(actual.value()).getReasonPhrase());
        return handleExceptionInternal(ex, null, headers, actual, request);
    }
}
