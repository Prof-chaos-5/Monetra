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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Detects unusual spending deterministically in Java using robust Median/MAD thresholds.
 * Handles sparse history and zero dispersion explicitly to avoid false positives.
 */
@Service
public class AnomalyService {

    private static final int MIN_SAMPLE_SIZE = 3;
    private static final BigDecimal MIN_ABSOLUTE_AMOUNT = new BigDecimal("500.00");
    private static final BigDecimal MAD_SCALE = new BigDecimal("3.00");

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

    @Transactional(readOnly = true)
    public List<AnomalyItem> detectAnomalies(LocalDate startDate, LocalDate endDate) {
        List<Transaction> allExpenses = transactionRepository.findAll(
                TransactionSpecifications.filterBy(
                        currentUser.getUserId(), TransactionType.EXPENSE, null, null, null, null, null),
                Sort.by(Sort.Direction.DESC, "date"));

        if (allExpenses.isEmpty()) {
            return List.of();
        }

        Map<Long, List<Transaction>> byCategory = new HashMap<>();
        for (Transaction tx : allExpenses) {
            byCategory.computeIfAbsent(tx.getCategory().getId(), ignored -> new ArrayList<>()).add(tx);
        }

        BigDecimal multiplier = MoneyUtils.normalize(properties.getAnalytics().getAnomalyMultiplier());
        List<AnomalyItem> anomalies = new ArrayList<>();

        for (List<Transaction> categoryTxs : byCategory.values()) {
            // Require minimum sample size so sparse history returns no false anomalies
            if (categoryTxs.size() < MIN_SAMPLE_SIZE) {
                continue;
            }

            List<BigDecimal> sortedAmounts = categoryTxs.stream()
                    .map(t -> MoneyUtils.normalize(t.getAmount()))
                    .sorted()
                    .toList();

            BigDecimal median = computeMedian(sortedAmounts);
            if (median.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            List<BigDecimal> absDeviations = sortedAmounts.stream()
                    .map(a -> a.subtract(median).abs())
                    .sorted()
                    .toList();
            BigDecimal mad = computeMedian(absDeviations);

            // When MAD == 0 (zero dispersion), fall back to multiplier * median; otherwise max(multiplier * median, median + 3 * MAD)
            BigDecimal multiplierThreshold = MoneyUtils.normalize(median.multiply(multiplier));
            BigDecimal madThreshold = mad.compareTo(BigDecimal.ZERO) == 0
                    ? multiplierThreshold
                    : MoneyUtils.normalize(median.add(mad.multiply(MAD_SCALE)));
            BigDecimal upperBound = multiplierThreshold.max(madThreshold);
            BigDecimal lowerBound = MoneyUtils.ZERO.max(MoneyUtils.normalize(median.subtract(mad.multiply(MAD_SCALE))));

            for (Transaction tx : categoryTxs) {
                if (!isWithinRange(tx.getDate(), startDate, endDate)) {
                    continue;
                }
                BigDecimal amount = MoneyUtils.normalize(tx.getAmount());
                if (amount.compareTo(MIN_ABSOLUTE_AMOUNT) < 0) {
                    continue;
                }
                if (amount.compareTo(upperBound) > 0) {
                    BigDecimal ratio = amount.divide(median, MoneyUtils.SCALE, MoneyUtils.ROUNDING);
                    String reason = mad.compareTo(BigDecimal.ZERO) == 0
                            ? String.format("Observed %.2f exceeds %.2fx category median (%.2f)", amount, multiplier, median)
                            : String.format("Observed %.2f exceeds robust median+MAD upper range (%.2f)", amount, upperBound);
                    anomalies.add(new AnomalyItem(
                            tx.getId(),
                            tx.getCategory().getId(),
                            tx.getCategory().getName(),
                            tx.getDate(),
                            amount,
                            median,
                            ratio,
                            lowerBound,
                            upperBound,
                            reason));
                }
            }
        }

        anomalies.sort(Comparator.comparing(AnomalyItem::ratioToAverage).reversed()
                .thenComparing(AnomalyItem::date, Comparator.reverseOrder()));
        return anomalies;
    }

    private BigDecimal computeMedian(List<BigDecimal> sorted) {
        int n = sorted.size();
        if (n % 2 == 1) {
            return MoneyUtils.normalize(sorted.get(n / 2));
        }
        return sorted.get(n / 2 - 1)
                .add(sorted.get(n / 2))
                .divide(BigDecimal.valueOf(2), MoneyUtils.SCALE, RoundingMode.HALF_EVEN);
    }

    private boolean isWithinRange(LocalDate date, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && date.isBefore(startDate)) {
            return false;
        }
        return endDate == null || !date.isAfter(endDate);
    }
}
