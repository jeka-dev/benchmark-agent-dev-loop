package com.example.library;

import jakarta.validation.constraints.NotBlank;
import java.util.stream.Collectors;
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

/** Returns problem details for errors, with 422 for missing or blank values and 400 for other invalid input. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String NOT_BLANK = NotBlank.class.getSimpleName();

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String missing = ex.getFieldErrors().stream()
                .filter(error -> NOT_BLANK.equals(error.getCode()))
                .map(FieldError::getField)
                .sorted()
                .collect(Collectors.joining(", "));
        if (missing.isEmpty()) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(unprocessable, "Missing or blank: " + missing);
        return handleExceptionInternal(ex, body, headers, unprocessable, request);
    }
}
