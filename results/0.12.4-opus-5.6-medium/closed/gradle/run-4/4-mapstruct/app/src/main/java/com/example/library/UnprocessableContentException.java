package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** A required value is missing or blank. */
public class UnprocessableContentException extends ResponseStatusException {

    public UnprocessableContentException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}
