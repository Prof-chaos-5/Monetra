package com.finsight.exception;

/**
 * Thrown when a request violates domain-level business rules (HTTP 400).
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
