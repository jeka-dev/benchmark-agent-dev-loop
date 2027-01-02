package com.example.library;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Refuses a missing or blank value with 422, and any other invalid value with 400. */
@Component
public class RequestValidator {

    private final Validator validator;

    public RequestValidator(Validator validator) {
        this.validator = validator;
    }

    /** A null request means that there was no body, so every value is missing. */
    public void check(Object request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Missing values");
        }
        var violations = validator.validate(request);
        if (violations.isEmpty()) {
            return;
        }
        boolean blank = violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
        throw new ResponseStatusException(blank ? HttpStatus.UNPROCESSABLE_CONTENT : HttpStatus.BAD_REQUEST,
                blank ? "Missing or blank value" : "Invalid value");
    }
}
