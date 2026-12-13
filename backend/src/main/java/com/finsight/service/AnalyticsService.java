package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.CategoryBreakdownItem;
import com.finsight.dto.MonthlyTrendItem;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.repository.CategoryAggregate;
import com.finsight.repository.MonthlyAggregate;
import com.finsight.repository.TransactionRepository;
import com.finsight.security.CurrentUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes deterministic financial analytics using {@link BigDecimal} arithmetic.
 */
@Service
public class AnalyticsService {

    private static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final TransactionRepository transactionRepository;
    private final CurrentUser currentUser;

    public AnalyticsService(TransactionRepository transactionRepository, CurrentUser currentUser) {
        this.transactionRepository = transactionRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse getSummary(LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);
        LocalDate effectiveStart = startDate != null ? startDate : MIN_DATE;
        LocalDate effectiveEnd = endDate != null ? endDate : MAX_DATE;

        List<CategoryAggregate> aggregates = transactionRepository.aggregateByCategory(
                currentUser.getUserId(), effectiveStart, effectiveEnd);

        BigDecimal totalIncome = MoneyUtils.ZERO;
        BigDecimal totalExpenditure = MoneyUtils.ZERO;
        for (CategoryAggregate agg : aggregates) {
            BigDecimal amount = MoneyUtils.normalize(agg.totalAmount());
            if (agg.type() == TransactionType.INCOME) {
                totalIncome = totalIncome.add(amount);
            } else {
                totalExpenditure = totalExpenditure.add(amount);
            }
        }

        BigDecimal netSavings = MoneyUtils.normalize(totalIncome.subtract(totalExpenditure));
        BigDecimal savingsRatePercent = computePercentage(netSavings, totalIncome);

        BigDecimal finalIncome = totalIncome;
        BigDecimal finalExpenditure = totalExpenditure;
        List<CategoryBreakdownItem> breakdown = aggregates.stream()
                .map(agg -> {
                    BigDecimal amount = MoneyUtils.normalize(agg.totalAmount());
                    BigDecimal typeTotal =
                            agg.type() == TransactionType.INCOME ? finalIncome : finalExpenditure;
                    return new CategoryBreakdownItem(
                            agg.categoryId(),
                            agg.categoryName(),
                            agg.type(),
                            amount,
                            computePercentage(amount, typeTotal));
                })
                .toList();

        return new AnalyticsSummaryResponse(
                startDate,
                endDate,
                totalIncome,
                totalExpenditure,
                netSavings,
                savingsRatePercent,
                breakdown);
    }

    @Transactional(readOnly = true)
    public List<MonthlyTrendItem> getTrends(LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);
        LocalDate effectiveStart = startDate != null ? startDate : MIN_DATE;
        LocalDate effectiveEnd = endDate != null ? endDate : MAX_DATE;

        List<MonthlyAggregate> aggregates = transactionRepository.aggregateByMonth(
                currentUser.getUserId(), effectiveStart, effectiveEnd);

        Map<YearMonth, BigDecimal[]> byMonth = new LinkedHashMap<>();
        for (MonthlyAggregate agg : aggregates) {
            YearMonth ym = YearMonth.of(agg.year(), agg.month());
            BigDecimal[] pair = byMonth.computeIfAbsent(
                    ym, ignored -> new BigDecimal[] {MoneyUtils.ZERO, MoneyUtils.ZERO});
            BigDecimal amount = MoneyUtils.normalize(agg.totalAmount());
            if (agg.type() == TransactionType.INCOME) {
                pair[0] = pair[0].add(amount);
            } else {
                pair[1] = pair[1].add(amount);
            }
        }

        return byMonth.entrySet().stream()
                .map(entry -> {
                    BigDecimal income = MoneyUtils.normalize(entry.getValue()[0]);
                    BigDecimal expense = MoneyUtils.normalize(entry.getValue()[1]);
                    BigDecimal net = MoneyUtils.normalize(income.subtract(expense));
                    return new MonthlyTrendItem(entry.getKey().toString(), income, expense, net);
                })
                .toList();
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("startDate must not be after endDate");
        }
    }

    private BigDecimal computePercentage(BigDecimal part, BigDecimal whole) {
        if (whole.compareTo(BigDecimal.ZERO) <= 0) {
            return MoneyUtils.ZERO;
        }
        return part.multiply(ONE_HUNDRED).divide(whole, MoneyUtils.SCALE, MoneyUtils.ROUNDING);
    }
}
