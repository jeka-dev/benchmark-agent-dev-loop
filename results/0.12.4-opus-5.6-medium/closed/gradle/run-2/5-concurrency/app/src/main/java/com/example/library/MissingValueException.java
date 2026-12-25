package com.example.library;

public class MissingValueException extends RuntimeException {

    public MissingValueException(String message) {
        super(message);
    }
}
