package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** A value is missing or blank. Other invalid input is a {@link BadRequestException}. */
public class UnprocessableContentException extends ResponseStatusException {

    public UnprocessableContentException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }
}
