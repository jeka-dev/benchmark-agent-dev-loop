package com.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
