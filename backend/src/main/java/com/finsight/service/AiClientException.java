package com.finsight.service;

/**
 * Thrown when an AI provider call fails, times out, or returns an invalid payload.
 */
public class AiClientException extends RuntimeException {

    public AiClientException(String message) {
        super(message);
    }

    public AiClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
