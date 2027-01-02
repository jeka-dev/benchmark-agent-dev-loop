package com.example.library;

import jakarta.validation.constraints.NotBlank;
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

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Answers 422 when a value is missing or blank; other invalid values keep the default 400. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        for (FieldError error : ex.getFieldErrors()) {
            if (NotBlank.class.getSimpleName().equals(error.getCode())) {
                HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
                ProblemDetail body = ProblemDetail.forStatusAndDetail(
                        unprocessable, error.getField() + " " + error.getDefaultMessage());
                return handleExceptionInternal(ex, body, headers, unprocessable, request);
            }
        }
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }
}
