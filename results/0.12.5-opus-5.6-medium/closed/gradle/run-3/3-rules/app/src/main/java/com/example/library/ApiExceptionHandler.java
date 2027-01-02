package com.example.library;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Renders errors as problem details, with 422 for missing or blank values and 400 for other invalid input. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String NOT_BLANK = NotBlank.class.getSimpleName();

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ex.getFieldErrors().stream()
                .filter(error -> NOT_BLANK.equals(error.getCode()))
                .findFirst()
                .map(error -> {
                    HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
                    ProblemDetail body = ProblemDetail.forStatusAndDetail(
                            unprocessable, error.getField() + " " + error.getDefaultMessage());
                    return handleExceptionInternal(ex, body, headers, unprocessable, request);
                })
                .orElseGet(() -> super.handleMethodArgumentNotValid(ex, headers, status, request));
    }
}
