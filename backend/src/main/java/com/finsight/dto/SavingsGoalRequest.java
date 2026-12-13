package com.finsight.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for creating a savings goal.
 */
public record SavingsGoalRequest(
        @NotBlank(message = "Goal name is required")
        @Size(max = 150, message = "Goal name must not exceed 150 characters")
        String name,

        @NotNull(message = "Target amount is required")
        @DecimalMin(value = "0.01", message = "Target amount must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Target amount must have at most 10 integer digits and 2 decimal places")
        BigDecimal targetAmount,

        @NotNull(message = "Monthly contribution is required")
        @DecimalMin(value = "0.00", message = "Monthly contribution must be zero or greater")
        @Digits(integer = 10, fraction = 2, message = "Monthly contribution must have at most 10 integer digits and 2 decimal places")
        BigDecimal monthlyContribution,

        @NotNull(message = "Target date is required")
        LocalDate targetDate) {
}
