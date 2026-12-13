package com.finsight.dto;

import com.finsight.entity.SavingsGoal;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Response representation of a user's savings goal.
 */
public record SavingsGoalResponse(
        Long id,
        String name,
        BigDecimal targetAmount,
        BigDecimal monthlyContribution,
        LocalDate targetDate) {

    public static SavingsGoalResponse from(SavingsGoal goal) {
        return new SavingsGoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getTargetAmount(),
                goal.getMonthlyContribution(),
                goal.getTargetDate());
    }
}
