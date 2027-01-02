package org.example.library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Answers 422 when a value is missing or blank; other invalid requests keep the default 400. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return e.getFieldErrors().stream()
                .filter(error -> "NotBlank".equals(error.getCode()))
                .findFirst()
                .map(error -> {
                    HttpStatus unprocessable = HttpStatus.UNPROCESSABLE_CONTENT;
                    ProblemDetail body = ProblemDetail.forStatusAndDetail(unprocessable,
                            error.getField() + " must not be blank");
                    return handleExceptionInternal(e, body, headers, unprocessable, request);
                })
                .orElseGet(() -> super.handleMethodArgumentNotValid(e, headers, status, request));
    }
}
