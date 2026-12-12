package com.finsight.exception;

/**
 * Thrown when a requested domain resource does not exist (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
