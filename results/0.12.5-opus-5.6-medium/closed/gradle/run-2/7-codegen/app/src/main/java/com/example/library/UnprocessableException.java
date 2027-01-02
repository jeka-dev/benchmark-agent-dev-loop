package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** A required value is missing or blank. */
public class UnprocessableException extends ResponseStatusException {

    public UnprocessableException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}
