package com.example.library;

/** A required value is missing or blank. */
class BlankValueException extends RuntimeException {

    BlankValueException(String message) {
        super(message);
    }

}
