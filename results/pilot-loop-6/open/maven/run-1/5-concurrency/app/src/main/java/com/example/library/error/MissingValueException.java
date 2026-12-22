package com.example.library.error;

/** A mandatory value is absent or blank. */
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
