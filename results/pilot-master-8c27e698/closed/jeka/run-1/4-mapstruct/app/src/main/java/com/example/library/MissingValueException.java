package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** A mandatory value is missing or blank. */
@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }

}
