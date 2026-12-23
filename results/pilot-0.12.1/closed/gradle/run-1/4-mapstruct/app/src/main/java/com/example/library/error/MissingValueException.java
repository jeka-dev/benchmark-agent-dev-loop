package com.example.library.error;

/** A required value is absent or blank. */
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
