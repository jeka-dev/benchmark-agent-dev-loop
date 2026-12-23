package app;

/** A required value is missing or blank. */
class MissingValueException extends RuntimeException {

    MissingValueException(String message) {
        super(message);
    }

}
