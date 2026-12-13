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
import com.finsight.repository.SavingsGoalRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import com.finsight.service.BudgetPromptContext.CategoryInput;
import com.finsight.service.BudgetPromptContext.SavingsGoalInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates, validates, and persists budgets atomically with guarded AI and deterministic fallback.
 */
@Service
public class BudgetService {

    private static final Logger log = LoggerFactory.getLogger(BudgetService.class);
    private static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);
    private static final int MAX_AI_ATTEMPTS = 2;

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;
    private final DeterministicBudgetPlanner deterministicPlanner;
    private final BudgetValidator budgetValidator;
    private final AiClient aiClient;

    public BudgetService(
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            SavingsGoalRepository savingsGoalRepository,
            UserRepository userRepository,
            CurrentUser currentUser,
            DeterministicBudgetPlanner deterministicPlanner,
            BudgetValidator budgetValidator,
            AiClient aiClient) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.deterministicPlanner = deterministicPlanner;
        this.budgetValidator = budgetValidator;
        this.aiClient = aiClient;
    }

    @Transactional
    public BudgetResponse generate(GenerateBudgetRequest request) {
        Long userId = currentUser.getUserId();
        BigDecimal totalIncome = MoneyUtils.normalize(request.totalIncome());
        BigDecimal minSavings = request.minimumSavingsTarget() == null
                ? MoneyUtils.ZERO
                : MoneyUtils.normalize(request.minimumSavingsTarget());

        if (minSavings.compareTo(totalIncome) > 0) {
            throw new BadRequestException("Minimum savings target cannot exceed total income");
        }

        List<Category> allCategories = categoryRepository.findByUserIdOrderByNameAsc(userId);
        Map<Long, Category> categoriesById = allCategories.stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        List<Category> expenseCategories = allCategories.stream()
                .filter(c -> c.getType() == TransactionType.EXPENSE)
                .sorted(Comparator.comparing(Category::getName))
                .toList();

        Map<Long, BigDecimal> historicalExpenses = loadHistoricalExpenseTotals(userId);

        BudgetPlanCandidate candidate = null;
        BudgetSource source = BudgetSource.FALLBACK;

        if (request.consentForAi() && !expenseCategories.isEmpty()) {
            BudgetPromptContext context = buildPromptContext(
                    userId, request, totalIncome, minSavings, expenseCategories, historicalExpenses);
            candidate = tryAiWithRetry(context, totalIncome, minSavings, categoriesById);
            if (candidate != null) {
                source = BudgetSource.AI;
            }
        }

        if (candidate == null) {
            candidate = deterministicPlanner.generate(
                    totalIncome, minSavings, expenseCategories, historicalExpenses);
            BudgetValidator.ValidationResult fallbackValidation =
                    budgetValidator.validate(candidate, totalIncome, minSavings, categoriesById);
            if (!fallbackValidation.valid()) {
                throw new IllegalStateException(
                        "Generated fallback budget failed validation: " + fallbackValidation.reason());
            }
            source = BudgetSource.FALLBACK;
        }

        Budget budget = new Budget(
                request.period(),
                request.startDate(),
                totalIncome,
                MoneyUtils.normalize(candidate.savingsTarget()),
                source);
        budget.setUser(userRepository.getReferenceById(userId));

        for (AllocationCandidate allocation : candidate.allocations()) {
            Category category = categoriesById.get(allocation.categoryId());
            budget.addAllocation(new BudgetAllocation(category, MoneyUtils.normalize(allocation.amount())));
        }

        Budget saved = budgetRepository.save(budget);
        return BudgetResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> listAll() {
        return budgetRepository.findAllByUserIdOrderByCreatedAtDesc(currentUser.getUserId()).stream()
                .map(BudgetResponse::from)
                .toList();
    }

    private BudgetPlanCandidate tryAiWithRetry(
            BudgetPromptContext context,
            BigDecimal totalIncome,
            BigDecimal minSavings,
            Map<Long, Category> categoriesById) {
        for (int attempt = 1; attempt <= MAX_AI_ATTEMPTS; attempt++) {
            try {
                BudgetPlanCandidate candidate = aiClient.generateBudget(context);
                BudgetValidator.ValidationResult validation =
                        budgetValidator.validate(candidate, totalIncome, minSavings, categoriesById);
                if (validation.valid()) {
                    return candidate;
                }
                log.warn("AI budget failed validation on attempt {}: {}", attempt, validation.reason());
            } catch (RuntimeException ex) {
                log.warn("AI budget generation failed on attempt {}: {}", attempt, ex.getMessage());
            }
        }
        return null;
    }

    private BudgetPromptContext buildPromptContext(
            Long userId,
            GenerateBudgetRequest request,
            BigDecimal totalIncome,
            BigDecimal minSavings,
            List<Category> expenseCategories,
            Map<Long, BigDecimal> historicalExpenses) {
        List<CategoryInput> categoryInputs = expenseCategories.stream()
                .map(c -> new CategoryInput(
                        c.getId(),
                        c.getName(),
                        historicalExpenses.getOrDefault(c.getId(), MoneyUtils.ZERO)))
                .toList();
        List<SavingsGoalInput> goalInputs = savingsGoalRepository.findAllByUserIdOrderByTargetDateAsc(userId).stream()
                .map(g -> new SavingsGoalInput(
                        g.getName(),
                        MoneyUtils.normalize(g.getTargetAmount()),
                        MoneyUtils.normalize(g.getMonthlyContribution())))
                .toList();
        return new BudgetPromptContext(
                request.period(), totalIncome, minSavings, categoryInputs, goalInputs);
    }

    private Map<Long, BigDecimal> loadHistoricalExpenseTotals(Long userId) {
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (CategoryAggregate agg : transactionRepository.aggregateByCategory(userId, MIN_DATE, MAX_DATE)) {
            if (agg.type() == TransactionType.EXPENSE && agg.totalAmount() != null) {
                totals.put(agg.categoryId(), MoneyUtils.normalize(agg.totalAmount()));
            }
        }
        return totals;
    }
}
