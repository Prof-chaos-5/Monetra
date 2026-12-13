package com.finsight.service;

import com.finsight.entity.BudgetPeriod;
import java.math.BigDecimal;
import java.util.List;

/**
 * Aggregated, PII-free input context for AI budget generation.
 */
public record BudgetPromptContext(
        BudgetPeriod period,
        BigDecimal totalIncome,
        BigDecimal minimumSavingsTarget,
        List<CategoryInput> expenseCategories,
        List<SavingsGoalInput> savingsGoals) {

    public record CategoryInput(
            Long categoryId,
            String categoryName,
            BigDecimal historicalTotal) {
    }

    public record SavingsGoalInput(
            String goalName,
            BigDecimal targetAmount,
            BigDecimal monthlyContribution) {
    }
}
