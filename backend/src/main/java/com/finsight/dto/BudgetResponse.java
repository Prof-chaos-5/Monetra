package com.finsight.dto;

import com.finsight.config.MoneyUtils;
import com.finsight.entity.Budget;
import com.finsight.entity.BudgetPeriod;
import com.finsight.entity.BudgetSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Response representation of a persisted budget and its category allocations.
 */
public record BudgetResponse(
        Long id,
        BudgetPeriod period,
        LocalDate startDate,
        BigDecimal totalIncome,
        BigDecimal savingsTarget,
        BigDecimal totalAllocated,
        BudgetSource source,
        Instant createdAt,
        List<BudgetAllocationResponse> allocations) {

    public static BudgetResponse from(Budget budget) {
        List<BudgetAllocationResponse> allocationDtos = budget.getAllocations().stream()
                .map(BudgetAllocationResponse::from)
                .toList();
        BigDecimal totalAllocated = allocationDtos.stream()
                .map(BudgetAllocationResponse::amount)
                .reduce(MoneyUtils.ZERO, BigDecimal::add);

        return new BudgetResponse(
                budget.getId(),
                budget.getPeriod(),
                budget.getStartDate(),
                budget.getTotalIncome(),
                budget.getSavingsTarget(),
                MoneyUtils.normalize(totalAllocated),
                budget.getSource(),
                budget.getCreatedAt(),
                allocationDtos);
    }
}
