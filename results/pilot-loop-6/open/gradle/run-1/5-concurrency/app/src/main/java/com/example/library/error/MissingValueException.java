package com.example.library.error;

public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
