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

/** Renders Spring MVC and application errors as RFC 9457 problem details. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Missing or blank values are answered with 422, other invalid values with the default 400. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            if (NotBlank.class.getSimpleName().equals(error.getCode())) {
                HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
                ProblemDetail body = ProblemDetail.forStatusAndDetail(unprocessable,
                        error.getField() + " " + error.getDefaultMessage());
                return handleExceptionInternal(ex, body, headers, unprocessable, request);
            }
        }
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }
}
