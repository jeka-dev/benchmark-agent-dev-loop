package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvalidCsvException extends ResponseStatusException {

    public InvalidCsvException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }

    public InvalidCsvException(String message, Throwable cause) {
        super(HttpStatus.BAD_REQUEST, message, cause);
    }
}
