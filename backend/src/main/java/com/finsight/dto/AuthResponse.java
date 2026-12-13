package com.finsight.dto;

/**
 * Authentication response containing a Bearer JWT access token.
 */
public record AuthResponse(
        String token,
        Long userId,
        String email) {
}
