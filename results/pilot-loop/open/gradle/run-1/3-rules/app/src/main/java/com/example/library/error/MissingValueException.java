package com.example.library.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** A required value is missing or blank. */
public class MissingValueException extends ResponseStatusException {

    public MissingValueException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}
