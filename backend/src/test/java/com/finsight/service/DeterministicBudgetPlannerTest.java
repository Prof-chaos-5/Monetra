package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DeterministicBudgetPlannerTest {

    private final DeterministicBudgetPlanner planner = new DeterministicBudgetPlanner();
    private final BudgetValidator validator = new BudgetValidator();

    @Test
    void scalesHistoricalExpensesToFitSpendableIncome() {
        Category rent = category(1L, "Rent");
        Category food = category(2L, "Food");
        List<Category> expenses = List.of(food, rent);

        // History: Rent 3000, Food 1000 (3:1 ratio). Income 3000, min savings 600 -> spendable 2400.
        BudgetPlanCandidate candidate = planner.generate(
                new BigDecimal("3000.00"),
                new BigDecimal("600.00"),
                expenses,
                Map.of(1L, new BigDecimal("3000.00"), 2L, new BigDecimal("1000.00")));

        assertThat(candidate.savingsTarget()).isEqualByComparingTo("600.00");
        assertThat(candidate.allocations()).hasSize(2);
        assertThat(candidate.allocations().get(0).amount()).isEqualByComparingTo("600.00");
        assertThat(candidate.allocations().get(1).amount()).isEqualByComparingTo("1800.00");
        assertThat(validator.validate(
                        candidate, new BigDecimal("3000.00"), new BigDecimal("600.00"),
                        Map.of(1L, rent, 2L, food)).valid())
                .isTrue();
    }

    @Test
    void usesFiftyThirtyTwentySplitWhenNoHistoryExists() {
        Category c1 = category(1L, "Dining");
        Category c2 = category(2L, "Groceries");
        Category c3 = category(3L, "Rent");
        List<Category> expenses = List.of(c1, c2, c3);

        // Income 1000.00, min savings 0 -> 20% savings (200.00), 800.00 split across 3 categories
        BudgetPlanCandidate candidate = planner.generate(
                new BigDecimal("1000.00"),
                BigDecimal.ZERO,
                expenses,
                Map.of());

        assertThat(candidate.savingsTarget()).isEqualByComparingTo("200.00");
        BigDecimal totalAlloc = candidate.allocations().stream()
                .map(AllocationCandidate::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalAlloc).isEqualByComparingTo("800.00");
        assertThat(validator.validate(
                        candidate, new BigDecimal("1000.00"), BigDecimal.ZERO,
                        Map.of(1L, c1, 2L, c2, 3L, c3)).valid())
                .isTrue();
    }

    @Test
    void handlesZeroIncomeGracefully() {
        Category rent = category(1L, "Rent");
        BudgetPlanCandidate candidate = planner.generate(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                List.of(rent),
                Map.of(1L, new BigDecimal("1000.00")));

        assertThat(candidate.savingsTarget()).isEqualByComparingTo("0.00");
        assertThat(candidate.allocations().get(0).amount()).isEqualByComparingTo("0.00");
        assertThat(validator.validate(
                        candidate, BigDecimal.ZERO, BigDecimal.ZERO, Map.of(1L, rent)).valid())
                .isTrue();
    }

    private Category category(Long id, String name) {
        Category c = new Category(name, TransactionType.EXPENSE);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }
}
