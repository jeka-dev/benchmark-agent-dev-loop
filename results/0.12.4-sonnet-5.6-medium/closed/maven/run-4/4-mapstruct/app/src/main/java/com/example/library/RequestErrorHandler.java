package com.example.library;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class RequestErrorHandler {

    /** 422 if a value is missing or blank, 400 for any other invalid value. */
    @ExceptionHandler
    void invalidValue(MethodArgumentNotValidException e, HttpServletResponse response) throws IOException {
        boolean blank = e.getBindingResult().getFieldErrors().stream()
                .anyMatch(error -> "NotBlank".equals(error.getCode()));
        // sendError keeps the same error body as every other refused request.
        response.sendError((blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST).value());
    }
}
