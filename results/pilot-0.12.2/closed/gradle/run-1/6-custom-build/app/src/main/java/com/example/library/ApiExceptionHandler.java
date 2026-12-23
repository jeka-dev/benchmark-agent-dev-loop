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

/** Returns errors as RFC 9457 problem details. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** A missing or blank value is a 422; any other invalid value keeps the default 400. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean missingValue = ex.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        if (!missingValue) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(unprocessable, ex.getBody().getDetail());
        return handleExceptionInternal(ex, body, headers, unprocessable, request);
    }
}
