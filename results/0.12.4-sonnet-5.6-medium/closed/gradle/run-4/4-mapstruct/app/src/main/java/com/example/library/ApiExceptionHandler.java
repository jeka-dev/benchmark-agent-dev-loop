package com.example.library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Renders errors as problem details, and answers 422 when a value is missing or blank.
 * Other invalid requests keep the default 400.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean blank = ex.getBindingResult().getFieldErrors().stream()
                .anyMatch(error -> "NotBlank".equals(error.getCode()));
        if (blank) {
            return unprocessable(ex, "A required value is missing or blank", headers, request);
        }
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Without a cause, nothing failed to parse: there was no body (or it was a JSON null).
        if (ex.getCause() == null) {
            return unprocessable(ex, "The request body is missing", headers, request);
        }
        return super.handleHttpMessageNotReadable(ex, headers, status, request);
    }

    private ResponseEntity<Object> unprocessable(Exception ex, String detail, HttpHeaders headers,
            WebRequest request) {
        HttpStatus status = HttpStatus.UNPROCESSABLE_CONTENT;
        return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(status, detail), headers, status,
                request);
    }
}
