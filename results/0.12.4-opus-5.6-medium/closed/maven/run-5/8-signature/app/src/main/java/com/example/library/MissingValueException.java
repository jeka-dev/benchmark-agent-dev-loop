package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class MissingValueException extends ResponseStatusException {

    public MissingValueException(String reason) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }
}
