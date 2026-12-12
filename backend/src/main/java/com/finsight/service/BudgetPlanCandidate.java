package com.finsight.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Candidate budget plan produced by the deterministic fallback or an AI client before validation.
 */
public record BudgetPlanCandidate(
        BigDecimal savingsTarget,
        List<AllocationCandidate> allocations) {

    public record AllocationCandidate(Long categoryId, BigDecimal amount) {
    }
}
