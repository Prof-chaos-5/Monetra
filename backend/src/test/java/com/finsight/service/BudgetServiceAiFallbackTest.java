package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finsight.dto.BudgetResponse;
import com.finsight.dto.GenerateBudgetRequest;
import com.finsight.entity.Budget;
import com.finsight.entity.BudgetPeriod;
import com.finsight.entity.BudgetSource;
import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.entity.User;
import com.finsight.repository.BudgetRepository;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.SavingsGoalRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BudgetServiceAiFallbackTest {

    @Mock
    private BudgetRepository budgetRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private SavingsGoalRepository savingsGoalRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUser currentUser;
    @Mock
    private AiClient aiClient;

    private BudgetService budgetService;

    @BeforeEach
    void setUp() {
        budgetService = new BudgetService(
                budgetRepository,
                categoryRepository,
                transactionRepository,
                savingsGoalRepository,
                userRepository,
                currentUser,
                new DeterministicBudgetPlanner(),
                new BudgetValidator(),
                aiClient);

        when(currentUser.getUserId()).thenReturn(1L);
        when(userRepository.getReferenceById(1L)).thenReturn(new User("u@example.com", "hash"));
        Category groceries = new Category("Groceries", TransactionType.EXPENSE);
        ReflectionTestUtils.setField(groceries, "id", 1L);
        when(categoryRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(groceries));
        when(transactionRepository.aggregateByCategory(any(), any(), any())).thenReturn(List.of());
        when(savingsGoalRepository.findAllByUserIdOrderByTargetDateAsc(1L)).thenReturn(List.of());
        when(budgetRepository.save(any(Budget.class))).thenAnswer(inv -> {
            Budget b = inv.getArgument(0);
            ReflectionTestUtils.setField(b, "id", 10L);
            return b;
        });
    }

    @Test
    void retriesOnceAndUsesAiWhenSecondAttemptSucceeds() {
        BudgetPlanCandidate validPlan = new BudgetPlanCandidate(
                new BigDecimal("1000.00"),
                List.of(new AllocationCandidate(1L, new BigDecimal("2000.00"))));

        when(aiClient.generateBudget(any()))
                .thenThrow(new AiClientException("429 Too Many Requests"))
                .thenReturn(validPlan);

        BudgetResponse response = budgetService.generate(new GenerateBudgetRequest(
                BudgetPeriod.MONTHLY,
                LocalDate.of(2026, 4, 1),
                new BigDecimal("3000.00"),
                new BigDecimal("500.00"),
                true));

        verify(aiClient, times(2)).generateBudget(any());
        assertThat(response.source()).isEqualTo(BudgetSource.AI);
        assertThat(response.savingsTarget()).isEqualByComparingTo("1000.00");
        assertThat(response.totalAllocated()).isEqualByComparingTo("2000.00");
    }

    @Test
    void degradesToFallbackWhenAiReturnsOverBudgetAllocation() {
        BudgetPlanCandidate overBudget = new BudgetPlanCandidate(
                new BigDecimal("500.00"),
                List.of(new AllocationCandidate(1L, new BigDecimal("5000.00"))));

        when(aiClient.generateBudget(any())).thenReturn(overBudget);

        BudgetResponse response = budgetService.generate(new GenerateBudgetRequest(
                BudgetPeriod.MONTHLY,
                LocalDate.of(2026, 4, 1),
                new BigDecimal("3000.00"),
                new BigDecimal("500.00"),
                true));

        verify(aiClient, times(2)).generateBudget(any());
        assertThat(response.source()).isEqualTo(BudgetSource.FALLBACK);
        assertThat(response.totalAllocated().add(response.savingsTarget()))
                .isLessThanOrEqualTo(new BigDecimal("3000.00"));
    }

    @Test
    void degradesToFallbackWhenAiThrowsOnBothAttempts() {
        when(aiClient.generateBudget(any()))
                .thenThrow(new AiClientException("Timeout"));

        BudgetResponse response = budgetService.generate(new GenerateBudgetRequest(
                BudgetPeriod.MONTHLY,
                LocalDate.of(2026, 4, 1),
                new BigDecimal("3000.00"),
                new BigDecimal("500.00"),
                true));

        verify(aiClient, times(2)).generateBudget(any());
        assertThat(response.source()).isEqualTo(BudgetSource.FALLBACK);
    }
}
