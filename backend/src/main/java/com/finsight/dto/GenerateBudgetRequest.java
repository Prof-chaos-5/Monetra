package com.finsight.dto;

import com.finsight.entity.BudgetPeriod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for generating and persisting a budget plan.
 */
public record GenerateBudgetRequest(
        @NotNull(message = "Budget period is required")
        BudgetPeriod period,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "Total income is required")
        @DecimalMin(value = "0.00", message = "Total income must be zero or greater")
        @Digits(integer = 10, fraction = 2, message = "Total income must have at most 10 integer digits and 2 decimal places")
        BigDecimal totalIncome,

        @DecimalMin(value = "0.00", message = "Minimum savings target must be zero or greater")
        @Digits(integer = 10, fraction = 2, message = "Minimum savings target must have at most 10 integer digits and 2 decimal places")
        BigDecimal minimumSavingsTarget,

        boolean consentForAi) {

    public GenerateBudgetRequest(
            BudgetPeriod period,
            LocalDate startDate,
            BigDecimal totalIncome,
            BigDecimal minimumSavingsTarget) {
        this(period, startDate, totalIncome, minimumSavingsTarget, false);
    }
}
