package com.sunflower.reputationrisk.mock.importer;

public class MockDataValidationException extends RuntimeException {
    public MockDataValidationException(String message) {
        super(message);
    }

    public MockDataValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
