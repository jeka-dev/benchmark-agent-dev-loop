package com.example.library.error;

/** A required value is missing or blank. */
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
