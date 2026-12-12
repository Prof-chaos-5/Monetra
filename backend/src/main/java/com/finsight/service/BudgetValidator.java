package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Validates candidate budget plans against deterministic financial rules.
 */
@Component
public class BudgetValidator {

    public record ValidationResult(boolean valid, String reason) {
        public static ValidationResult ok() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult fail(String reason) {
            return new ValidationResult(false, reason);
        }
    }

    /**
     * Validates a candidate budget plan against all financial rules:
     * <ul>
     *   <li>Every allocation amount is >= 0.</li>
     *   <li>Every category exists and is an EXPENSE category.</li>
     *   <li>No category appears twice.</li>
     *   <li>Sum(allocations) + savingsTarget <= availableIncome (computed independently in Java).</li>
     *   <li>savingsTarget >= minimumSavingsTarget.</li>
     * </ul>
     */
    public ValidationResult validate(
            BudgetPlanCandidate candidate,
            BigDecimal availableIncome,
            BigDecimal minimumSavingsTarget,
            Map<Long, Category> categoriesById) {
        if (candidate == null) {
            return ValidationResult.fail("Budget plan must not be null");
        }
        if (availableIncome == null || availableIncome.compareTo(BigDecimal.ZERO) < 0) {
            return ValidationResult.fail("Available income must be >= 0");
        }
        if (minimumSavingsTarget == null || minimumSavingsTarget.compareTo(BigDecimal.ZERO) < 0) {
            return ValidationResult.fail("Minimum savings target must be >= 0");
        }
        if (candidate.savingsTarget() == null || candidate.savingsTarget().compareTo(BigDecimal.ZERO) < 0) {
            return ValidationResult.fail("Savings target must be >= 0");
        }

        BigDecimal normalizedIncome = MoneyUtils.normalize(availableIncome);
        BigDecimal normalizedMinSavings = MoneyUtils.normalize(minimumSavingsTarget);
        BigDecimal normalizedSavings = MoneyUtils.normalize(candidate.savingsTarget());

        if (normalizedSavings.compareTo(normalizedMinSavings) < 0) {
            return ValidationResult.fail("Savings target is below the requested minimum");
        }
        if (candidate.allocations() == null) {
            return ValidationResult.fail("Allocations list must not be null");
        }

        Set<Long> seenCategoryIds = new HashSet<>();
        BigDecimal allocationSum = MoneyUtils.ZERO;

        for (AllocationCandidate allocation : candidate.allocations()) {
            if (allocation == null || allocation.categoryId() == null) {
                return ValidationResult.fail("Allocation category ID is required");
            }
            if (!seenCategoryIds.add(allocation.categoryId())) {
                return ValidationResult.fail("Duplicate category in allocations: " + allocation.categoryId());
            }
            Category category = categoriesById == null ? null : categoriesById.get(allocation.categoryId());
            if (category == null) {
                return ValidationResult.fail("Unknown category: " + allocation.categoryId());
            }
            if (category.getType() != TransactionType.EXPENSE) {
                return ValidationResult.fail("Category is not an EXPENSE category: " + allocation.categoryId());
            }
            if (allocation.amount() == null || allocation.amount().compareTo(BigDecimal.ZERO) < 0) {
                return ValidationResult.fail("Allocation amount must be >= 0 for category: " + allocation.categoryId());
            }
            allocationSum = allocationSum.add(MoneyUtils.normalize(allocation.amount()));
        }

        BigDecimal totalPlanned = allocationSum.add(normalizedSavings);
        if (totalPlanned.compareTo(normalizedIncome) > 0) {
            return ValidationResult.fail("Sum of allocations and savings target exceeds available income");
        }

        return ValidationResult.ok();
    }
}
