package com.example.library;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Answers 422 when a required value is missing or blank; other invalid requests stay 400. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<String> missing = ex.getBindingResult().getFieldErrors().stream()
                .filter(error -> NotBlank.class.getSimpleName().equals(error.getCode()))
                .map(FieldError::getField)
                .sorted()
                .toList();
        if (missing.isEmpty()) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        MissingValueException failure =
                new MissingValueException("Missing or blank: " + String.join(", ", missing));
        return handleExceptionInternal(ex, failure.getBody(), headers, failure.getStatusCode(), request);
    }
}
