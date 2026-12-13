package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.MonthlyTrendItem;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.repository.CategoryAggregate;
import com.finsight.repository.MonthlyAggregate;
import com.finsight.repository.TransactionRepository;
import com.finsight.security.CurrentUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void getSummaryComputesTotalsSavingsRateAndBreakdown() {
        when(currentUser.getUserId()).thenReturn(1L);
        when(transactionRepository.aggregateByCategory(any(), any(), any()))
                .thenReturn(List.of(
                        new CategoryAggregate(1L, "Salary", TransactionType.INCOME, new BigDecimal("5000.00")),
                        new CategoryAggregate(2L, "Rent", TransactionType.EXPENSE, new BigDecimal("1500.00")),
                        new CategoryAggregate(3L, "Groceries", TransactionType.EXPENSE, new BigDecimal("500.00"))));

        AnalyticsSummaryResponse summary = analyticsService.getSummary(
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

        assertThat(summary.totalIncome()).isEqualByComparingTo("5000.00");
        assertThat(summary.totalExpenditure()).isEqualByComparingTo("2000.00");
        assertThat(summary.netSavings()).isEqualByComparingTo("3000.00");
        assertThat(summary.savingsRatePercent()).isEqualByComparingTo("60.00");
        assertThat(summary.categoryBreakdown()).hasSize(3);
        assertThat(summary.categoryBreakdown().get(1).percentageOfTypeTotal())
                .isEqualByComparingTo("75.00");
        assertThat(summary.categoryBreakdown().get(2).percentageOfTypeTotal())
                .isEqualByComparingTo("25.00");
    }

    @Test
    void getSummaryHandlesZeroIncomeWithoutDivisionByZero() {
        when(currentUser.getUserId()).thenReturn(1L);
        when(transactionRepository.aggregateByCategory(any(), any(), any()))
                .thenReturn(List.of(
                        new CategoryAggregate(2L, "Rent", TransactionType.EXPENSE, new BigDecimal("1200.00"))));

        AnalyticsSummaryResponse summary = analyticsService.getSummary(null, null);

        assertThat(summary.totalIncome()).isEqualByComparingTo("0.00");
        assertThat(summary.totalExpenditure()).isEqualByComparingTo("1200.00");
        assertThat(summary.netSavings()).isEqualByComparingTo("-1200.00");
        assertThat(summary.savingsRatePercent()).isEqualByComparingTo("0.00");
    }

    @Test
    void getSummaryThrowsBadRequestWhenStartDateAfterEndDate() {
        assertThatThrownBy(() -> analyticsService.getSummary(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 1)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void getTrendsGroupsByMonthChronologically() {
        when(currentUser.getUserId()).thenReturn(1L);
        when(transactionRepository.aggregateByMonth(any(), any(), any()))
                .thenReturn(List.of(
                        new MonthlyAggregate(2026, 2, TransactionType.INCOME, new BigDecimal("4000.00")),
                        new MonthlyAggregate(2026, 2, TransactionType.EXPENSE, new BigDecimal("1500.00")),
                        new MonthlyAggregate(2026, 3, TransactionType.EXPENSE, new BigDecimal("800.00"))));

        List<MonthlyTrendItem> trends = analyticsService.getTrends(null, null);

        assertThat(trends).hasSize(2);
        assertThat(trends.get(0).month()).isEqualTo("2026-02");
        assertThat(trends.get(0).netSavings()).isEqualByComparingTo("2500.00");
        assertThat(trends.get(1).month()).isEqualTo("2026-03");
        assertThat(trends.get(1).totalIncome()).isEqualByComparingTo("0.00");
        assertThat(trends.get(1).netSavings()).isEqualByComparingTo("-800.00");
    }
}
