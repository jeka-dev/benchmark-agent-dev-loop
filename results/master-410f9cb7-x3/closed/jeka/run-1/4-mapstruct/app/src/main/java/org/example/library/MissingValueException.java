package org.example.library;

/** A required value is missing or blank. */
public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }

}
