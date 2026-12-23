package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** A required value is missing or blank. Other invalid requests are {@link BadRequestException}s. */
@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }

}
