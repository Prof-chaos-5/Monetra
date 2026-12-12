package com.finsight.dto;

import com.finsight.entity.BudgetAllocation;
import java.math.BigDecimal;

/**
 * Response representation of a single category allocation within a budget.
 */
public record BudgetAllocationResponse(
        Long categoryId,
        String categoryName,
        BigDecimal amount) {

    public static BudgetAllocationResponse from(BudgetAllocation allocation) {
        return new BudgetAllocationResponse(
                allocation.getCategory().getId(),
                allocation.getCategory().getName(),
                allocation.getAmount());
    }
}
