package com.finsight.service;

import com.finsight.config.FinSightProperties;
import com.finsight.config.MoneyUtils;
import com.finsight.dto.AnomalyItem;
import com.finsight.entity.Transaction;
import com.finsight.entity.TransactionType;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.TransactionSpecifications;
import com.finsight.security.CurrentUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Detects anomalous expense transactions deterministically in Java.
 */
@Service
public class AnomalyService {

    private final TransactionRepository transactionRepository;
    private final FinSightProperties properties;
    private final CurrentUser currentUser;

    public AnomalyService(
            TransactionRepository transactionRepository,
            FinSightProperties properties,
            CurrentUser currentUser) {
        this.transactionRepository = transactionRepository;
        this.properties = properties;
        this.currentUser = currentUser;
    }

    /**
     * Flags expense transactions whose amount exceeds {@code anomalyMultiplier * categoryMonthlyAverage}.
     * Category monthly averages are computed across all historical expense transactions for each category.
     */
    @Transactional(readOnly = true)
    public List<AnomalyItem> detectAnomalies(LocalDate startDate, LocalDate endDate) {
        List<Transaction> allExpenses = transactionRepository.findAll(
                TransactionSpecifications.filterBy(
                        currentUser.getUserId(), TransactionType.EXPENSE, null, null, null, null, null),
                Sort.by(Sort.Direction.DESC, "date"));

        if (allExpenses.isEmpty()) {
            return List.of();
        }

        Map<Long, BigDecimal> categoryTotals = new HashMap<>();
        Map<Long, Set<YearMonth>> categoryMonths = new HashMap<>();

        for (Transaction tx : allExpenses) {
            Long catId = tx.getCategory().getId();
            BigDecimal amount = MoneyUtils.normalize(tx.getAmount());
            categoryTotals.merge(catId, amount, BigDecimal::add);
            categoryMonths.computeIfAbsent(catId, ignored -> new HashSet<>())
                    .add(YearMonth.from(tx.getDate()));
        }

        Map<Long, BigDecimal> monthlyAverages = new HashMap<>();
        for (Map.Entry<Long, BigDecimal> entry : categoryTotals.entrySet()) {
            int monthCount = Math.max(1, categoryMonths.get(entry.getKey()).size());
            BigDecimal avg = entry.getValue()
                    .divide(BigDecimal.valueOf(monthCount), MoneyUtils.SCALE, MoneyUtils.ROUNDING);
            monthlyAverages.put(entry.getKey(), avg);
        }

        BigDecimal multiplier = MoneyUtils.normalize(properties.getAnalytics().getAnomalyMultiplier());
        List<AnomalyItem> anomalies = new ArrayList<>();

        for (Transaction tx : allExpenses) {
            if (!isWithinRange(tx.getDate(), startDate, endDate)) {
                continue;
            }
            Long catId = tx.getCategory().getId();
            BigDecimal monthlyAvg = monthlyAverages.getOrDefault(catId, MoneyUtils.ZERO);
            if (monthlyAvg.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal threshold = MoneyUtils.normalize(monthlyAvg.multiply(multiplier));
            BigDecimal amount = MoneyUtils.normalize(tx.getAmount());
            if (amount.compareTo(threshold) > 0) {
                BigDecimal ratio = amount.divide(monthlyAvg, MoneyUtils.SCALE, MoneyUtils.ROUNDING);
                anomalies.add(new AnomalyItem(
                        tx.getId(),
                        catId,
                        tx.getCategory().getName(),
                        tx.getDate(),
                        amount,
                        monthlyAvg,
                        ratio));
            }
        }

        anomalies.sort(Comparator.comparing(AnomalyItem::ratioToAverage).reversed()
                .thenComparing(AnomalyItem::date, Comparator.reverseOrder()));
        return anomalies;
    }

    private boolean isWithinRange(LocalDate date, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && date.isBefore(startDate)) {
            return false;
        }
        return endDate == null || !date.isAfter(endDate);
    }
}
