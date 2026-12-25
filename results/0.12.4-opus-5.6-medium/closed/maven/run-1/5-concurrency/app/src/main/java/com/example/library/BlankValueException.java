package com.example.library;

/** A required value is missing or blank. */
public class BlankValueException extends RuntimeException {

    public BlankValueException(String message) {
        super(message);
    }
}
