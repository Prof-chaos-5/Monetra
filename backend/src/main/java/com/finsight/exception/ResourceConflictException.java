package com.finsight.exception;

/**
 * Thrown when an operation conflicts with existing state or constraints (HTTP 409).
 */
public class ResourceConflictException extends RuntimeException {

    public ResourceConflictException(String message) {
        super(message);
    }
}
