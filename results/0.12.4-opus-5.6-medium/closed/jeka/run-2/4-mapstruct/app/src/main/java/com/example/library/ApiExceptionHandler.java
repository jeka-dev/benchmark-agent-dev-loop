package com.example.library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Returns errors as RFC 9457 problem details, with a 422 when a required value is missing or blank. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            if ("NotBlank".equals(error.getCode())) {
                HttpStatus missingValue = HttpStatus.UNPROCESSABLE_CONTENT;
                ProblemDetail body = ProblemDetail.forStatusAndDetail(missingValue,
                        error.getField() + " " + error.getDefaultMessage());
                return handleExceptionInternal(ex, body, headers, missingValue, request);
            }
        }
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }
}
