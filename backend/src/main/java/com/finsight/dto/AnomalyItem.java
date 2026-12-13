package com.finsight.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Expense transaction flagged deterministically as unusual spending (not fraud detection).
 */
public record AnomalyItem(
        Long transactionId,
        Long categoryId,
        String categoryName,
        LocalDate date,
        BigDecimal amount,
        BigDecimal categoryMonthlyAverage,
        BigDecimal ratioToAverage,
        BigDecimal expectedMin,
        BigDecimal expectedMax,
        String reason) {
}
