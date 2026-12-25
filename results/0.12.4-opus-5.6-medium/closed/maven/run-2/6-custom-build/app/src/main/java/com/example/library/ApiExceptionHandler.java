package com.example.library;

import java.util.List;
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

/** Answers 422 when a required value is missing or blank; other invalid requests keep Spring's default, 400. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> blanks = ex.getFieldErrors().stream()
                .filter(error -> "NotBlank".equals(error.getCode()))
                .toList();
        if (blanks.isEmpty()) {
            return super.handleMethodArgumentNotValid(ex, headers, status, request);
        }
        String detail = blanks.stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
        return handleExceptionInternal(
                ex, ProblemDetail.forStatusAndDetail(unprocessable, detail), headers, unprocessable, request);
    }
}
