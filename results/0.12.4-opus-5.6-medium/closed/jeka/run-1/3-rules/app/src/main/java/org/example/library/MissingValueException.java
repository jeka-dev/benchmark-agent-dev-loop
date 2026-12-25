package org.example.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** A required value is absent or blank. */
@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
