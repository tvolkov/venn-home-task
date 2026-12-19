package ca.venn.velocity.file;

class InvalidLoadException extends RuntimeException {

    InvalidLoadException(String message) {
        super(message);
    }

    InvalidLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
