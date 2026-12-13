package com.finsight.security;

/**
 * Authenticated user principal stored in the Spring Security context.
 */
public record UserPrincipal(Long id, String email) {
}
