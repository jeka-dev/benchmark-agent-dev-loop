package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvalidCsvException extends ResponseStatusException {

    public InvalidCsvException(String reason) {
        super(HttpStatus.BAD_REQUEST, reason);
    }

    public InvalidCsvException(String reason, Throwable cause) {
        super(HttpStatus.BAD_REQUEST, reason, cause);
    }
}
