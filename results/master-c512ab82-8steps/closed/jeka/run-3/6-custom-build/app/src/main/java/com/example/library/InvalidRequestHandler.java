package com.example.library;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Answers 422 when a value is missing or blank. Other invalid requests keep the default status, 400. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE) // before the default handler of Spring Boot
public class InvalidRequestHandler {

    @ExceptionHandler
    public ProblemDetail handle(MethodArgumentNotValidException e) {
        ProblemDetail problem = e.getBody();
        if (e.getAllErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()))) {
            problem.setStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        return problem;
    }
}
