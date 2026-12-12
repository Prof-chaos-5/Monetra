package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.dto.BudgetResponse;
import com.finsight.dto.GenerateBudgetRequest;
import com.finsight.entity.Budget;
import com.finsight.entity.BudgetAllocation;
import com.finsight.entity.BudgetSource;
import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.repository.BudgetRepository;
import com.finsight.repository.CategoryAggregate;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates, validates, and persists budgets atomically.
 */
@Service
public class BudgetService {

    private static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final DeterministicBudgetPlanner deterministicPlanner;
    private final BudgetValidator budgetValidator;

    public BudgetService(
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            DeterministicBudgetPlanner deterministicPlanner,
            BudgetValidator budgetValidator) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.deterministicPlanner = deterministicPlanner;
        this.budgetValidator = budgetValidator;
    }

    @Transactional
    public BudgetResponse generate(GenerateBudgetRequest request) {
        BigDecimal totalIncome = MoneyUtils.normalize(request.totalIncome());
        BigDecimal minSavings = request.minimumSavingsTarget() == null
                ? MoneyUtils.ZERO
                : MoneyUtils.normalize(request.minimumSavingsTarget());

        if (minSavings.compareTo(totalIncome) > 0) {
            throw new BadRequestException("Minimum savings target cannot exceed total income");
        }

        List<Category> allCategories = categoryRepository.findAll();
        Map<Long, Category> categoriesById = allCategories.stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        List<Category> expenseCategories = allCategories.stream()
                .filter(c -> c.getType() == TransactionType.EXPENSE)
                .sorted(Comparator.comparing(Category::getName))
                .toList();

        Map<Long, BigDecimal> historicalExpenses = loadHistoricalExpenseTotals();
        BudgetPlanCandidate candidate = deterministicPlanner.generate(
                totalIncome, minSavings, expenseCategories, historicalExpenses);

        BudgetValidator.ValidationResult validation =
                budgetValidator.validate(candidate, totalIncome, minSavings, categoriesById);
        if (!validation.valid()) {
            throw new IllegalStateException("Generated fallback budget failed validation: " + validation.reason());
        }

        Budget budget = new Budget(
                request.period(),
                request.startDate(),
                totalIncome,
                MoneyUtils.normalize(candidate.savingsTarget()),
                BudgetSource.FALLBACK);

        for (AllocationCandidate allocation : candidate.allocations()) {
            Category category = categoriesById.get(allocation.categoryId());
            budget.addAllocation(new BudgetAllocation(category, MoneyUtils.normalize(allocation.amount())));
        }

        Budget saved = budgetRepository.save(budget);
        return BudgetResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> listAll() {
        return budgetRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(BudgetResponse::from)
                .toList();
    }

    private Map<Long, BigDecimal> loadHistoricalExpenseTotals() {
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (CategoryAggregate agg : transactionRepository.aggregateByCategory(MIN_DATE, MAX_DATE)) {
            if (agg.type() == TransactionType.EXPENSE && agg.totalAmount() != null) {
                totals.put(agg.categoryId(), MoneyUtils.normalize(agg.totalAmount()));
            }
        }
        return totals;
    }
}
