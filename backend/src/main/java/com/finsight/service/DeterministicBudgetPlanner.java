package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.entity.Category;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Deterministic budget generator that requires no network or AI access.
 *
 * <p>Scales historical expense category averages to fit available income after the savings target,
 * or falls back to a 50/30/20 split (20% savings, 80% expenses) when no history exists.
 */
@Component
public class DeterministicBudgetPlanner {

    private static final BigDecimal TWENTY_PERCENT = new BigDecimal("0.20");

    public BudgetPlanCandidate generate(
            BigDecimal availableIncome,
            BigDecimal minimumSavingsTarget,
            List<Category> expenseCategories,
            Map<Long, BigDecimal> historicalExpenseTotalsByCategory) {
        BigDecimal income = MoneyUtils.normalize(availableIncome);
        BigDecimal minSavings = MoneyUtils.normalize(minimumSavingsTarget);

        boolean hasHistory = historicalExpenseTotalsByCategory != null
                && historicalExpenseTotalsByCategory.values().stream()
                        .anyMatch(v -> v != null && v.compareTo(BigDecimal.ZERO) > 0);

        BigDecimal savingsTarget = hasHistory
                ? minSavings
                : minSavings.max(MoneyUtils.normalize(income.multiply(TWENTY_PERCENT)));

        if (savingsTarget.compareTo(income) > 0) {
            savingsTarget = income;
        }

        BigDecimal spendable = MoneyUtils.normalize(income.subtract(savingsTarget));
        if (expenseCategories == null || expenseCategories.isEmpty() || spendable.compareTo(BigDecimal.ZERO) <= 0) {
            List<AllocationCandidate> zeroAllocations = expenseCategories == null
                    ? List.of()
                    : expenseCategories.stream()
                            .map(c -> new AllocationCandidate(c.getId(), MoneyUtils.ZERO))
                            .toList();
            return new BudgetPlanCandidate(savingsTarget, zeroAllocations);
        }

        List<AllocationCandidate> allocations = hasHistory
                ? scaleHistorical(spendable, expenseCategories, historicalExpenseTotalsByCategory)
                : distributeEvenly(spendable, expenseCategories);

        return new BudgetPlanCandidate(savingsTarget, allocations);
    }

    private List<AllocationCandidate> scaleHistorical(
            BigDecimal spendable,
            List<Category> expenseCategories,
            Map<Long, BigDecimal> historicalTotals) {
        BigDecimal totalHistory = MoneyUtils.ZERO;
        for (Category category : expenseCategories) {
            BigDecimal hist = historicalTotals.getOrDefault(category.getId(), BigDecimal.ZERO);
            if (hist.compareTo(BigDecimal.ZERO) > 0) {
                totalHistory = totalHistory.add(hist);
            }
        }
        if (totalHistory.compareTo(BigDecimal.ZERO) <= 0) {
            return distributeEvenly(spendable, expenseCategories);
        }

        List<BigDecimal> amounts = new ArrayList<>(expenseCategories.size());
        BigDecimal allocatedSum = MoneyUtils.ZERO;
        for (Category category : expenseCategories) {
            BigDecimal hist = historicalTotals.getOrDefault(category.getId(), BigDecimal.ZERO);
            BigDecimal scaled = hist.compareTo(BigDecimal.ZERO) <= 0
                    ? MoneyUtils.ZERO
                    : spendable.multiply(hist).divide(totalHistory, MoneyUtils.SCALE, MoneyUtils.ROUNDING);
            amounts.add(scaled);
            allocatedSum = allocatedSum.add(scaled);
        }

        reconcileRounding(expenseCategories, amounts, allocatedSum, spendable);
        return toCandidates(expenseCategories, amounts);
    }

    private List<AllocationCandidate> distributeEvenly(BigDecimal spendable, List<Category> expenseCategories) {
        BigDecimal count = BigDecimal.valueOf(expenseCategories.size());
        BigDecimal perCategory = spendable.divide(count, MoneyUtils.SCALE, MoneyUtils.ROUNDING);

        List<BigDecimal> amounts = new ArrayList<>(expenseCategories.size());
        BigDecimal allocatedSum = MoneyUtils.ZERO;
        for (int i = 0; i < expenseCategories.size(); i++) {
            amounts.add(perCategory);
            allocatedSum = allocatedSum.add(perCategory);
        }

        reconcileRounding(expenseCategories, amounts, allocatedSum, spendable);
        return toCandidates(expenseCategories, amounts);
    }

    /**
     * Adjusts for HALF_EVEN rounding drift so sum(allocations) never exceeds {@code spendable}.
     */
    private void reconcileRounding(
            List<Category> categories,
            List<BigDecimal> amounts,
            BigDecimal allocatedSum,
            BigDecimal spendable) {
        BigDecimal diff = spendable.subtract(allocatedSum);
        if (diff.compareTo(BigDecimal.ZERO) == 0 || amounts.isEmpty()) {
            return;
        }
        // Apply small rounding remainder to the largest allocation (or first if all zero)
        int targetIdx = 0;
        for (int i = 1; i < categories.size(); i++) {
            if (amounts.get(i).compareTo(amounts.get(targetIdx)) > 0) {
                targetIdx = i;
            }
        }
        BigDecimal adjusted = MoneyUtils.normalize(amounts.get(targetIdx).add(diff));
        if (adjusted.compareTo(BigDecimal.ZERO) >= 0) {
            amounts.set(targetIdx, adjusted);
        }
    }

    private List<AllocationCandidate> toCandidates(List<Category> categories, List<BigDecimal> amounts) {
        List<AllocationCandidate> result = new ArrayList<>(categories.size());
        for (int i = 0; i < categories.size(); i++) {
            result.add(new AllocationCandidate(categories.get(i).getId(), amounts.get(i)));
        }
        return result;
    }
}
