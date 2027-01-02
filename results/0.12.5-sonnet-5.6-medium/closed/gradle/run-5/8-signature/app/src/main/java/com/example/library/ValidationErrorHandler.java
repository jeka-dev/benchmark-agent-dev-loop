package com.example.library;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ValidationErrorHandler {

    /** A missing or blank value is a 422; other invalid values, such as too long ones, stay a 400. */
    @ExceptionHandler
    public void handle(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getFieldErrors().stream().anyMatch(error -> "NotBlank".equals(error.getCode()));
        response.sendError((blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST).value());
    }
}
