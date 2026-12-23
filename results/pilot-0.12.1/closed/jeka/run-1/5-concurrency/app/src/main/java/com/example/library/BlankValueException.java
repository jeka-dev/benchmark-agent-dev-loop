package com.example.library;

/** A CSV line has a missing or blank value. */
class BlankValueException extends InvalidCsvException {

    BlankValueException(String message) {
        super(message);
    }

}
