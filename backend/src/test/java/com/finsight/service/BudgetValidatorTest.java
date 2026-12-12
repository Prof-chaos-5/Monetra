package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import com.finsight.service.BudgetValidator.ValidationResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class BudgetValidatorTest {

    private final BudgetValidator validator = new BudgetValidator();

    @Test
    void acceptsValidPlanAtExactIncomeBoundary() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE),
                2L, category(2L, "Rent", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("1000.00"),
                List.of(
                        new AllocationCandidate(1L, new BigDecimal("500.00")),
                        new AllocationCandidate(2L, new BigDecimal("1500.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("3000.00"), new BigDecimal("1000.00"), categories);

        assertThat(result.valid()).isTrue();
    }

    @Test
    void acceptsZeroIncomeWithZeroAllocationsAndZeroSavings() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                BigDecimal.ZERO,
                List.of(new AllocationCandidate(1L, BigDecimal.ZERO)));

        ValidationResult result = validator.validate(
                candidate, BigDecimal.ZERO, BigDecimal.ZERO, categories);

        assertThat(result.valid()).isTrue();
    }

    @Test
    void acceptsHugeValuesWithinNumeric12_2() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Housing", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("4999999999.99"),
                List.of(new AllocationCandidate(1L, new BigDecimal("5000000000.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("9999999999.99"), new BigDecimal("1000000.00"), categories);

        assertThat(result.valid()).isTrue();
    }

    @Test
    void rejectsNegativeAllocation() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(new AllocationCandidate(1L, new BigDecimal("-0.01"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains(">= 0");
    }

    @Test
    void rejectsUnknownCategory() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(new AllocationCandidate(99L, new BigDecimal("100.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains("Unknown category");
    }

    @Test
    void rejectsIncomeCategoryInAllocations() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Salary", TransactionType.INCOME));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(new AllocationCandidate(1L, new BigDecimal("100.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains("EXPENSE");
    }

    @Test
    void rejectsDuplicateCategory() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(
                        new AllocationCandidate(1L, new BigDecimal("100.00")),
                        new AllocationCandidate(1L, new BigDecimal("200.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains("Duplicate category");
    }

    @Test
    void rejectsOverBudgetByOneCent() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(new AllocationCandidate(1L, new BigDecimal("1500.01"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains("exceeds available income");
    }

    @Test
    void rejectsSavingsBelowMinimumByOneCent() {
        Map<Long, Category> categories = Map.of(
                1L, category(1L, "Groceries", TransactionType.EXPENSE));
        BudgetPlanCandidate candidate = new BudgetPlanCandidate(
                new BigDecimal("499.99"),
                List.of(new AllocationCandidate(1L, new BigDecimal("1000.00"))));

        ValidationResult result = validator.validate(
                candidate, new BigDecimal("2000.00"), new BigDecimal("500.00"), categories);

        assertThat(result.valid()).isFalse();
        assertThat(result.reason()).contains("below the requested minimum");
    }

    private Category category(Long id, String name, TransactionType type) {
        Category c = new Category(name, type);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }
}
