package dev.ledgerly.copilot.model;

public class ModelCallException extends RuntimeException {
    public ModelCallException(String message, Throwable cause) {
        super(message, cause);
    }
}
