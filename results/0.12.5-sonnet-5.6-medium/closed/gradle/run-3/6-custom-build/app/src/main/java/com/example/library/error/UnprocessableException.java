package com.example.library.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class UnprocessableException extends ResponseStatusException {

    public UnprocessableException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}
