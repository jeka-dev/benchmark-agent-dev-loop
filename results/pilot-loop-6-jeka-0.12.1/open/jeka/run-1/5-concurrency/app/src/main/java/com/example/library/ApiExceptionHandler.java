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

import java.util.Optional;

/** Returns errors as problem details, with 422 instead of 400 when a value is missing or blank. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Optional<FieldError> blank = ex.getFieldErrors().stream()
                .filter(error -> "NotBlank".equals(error.getCode()))
                .findFirst();
        if (blank.isEmpty()) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(
                unprocessable, blank.get().getField() + " " + blank.get().getDefaultMessage());
        return handleExceptionInternal(ex, body, headers, unprocessable, request);
    }

}
