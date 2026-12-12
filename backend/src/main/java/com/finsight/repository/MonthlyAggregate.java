package com.finsight.repository;

import com.finsight.entity.TransactionType;
import java.math.BigDecimal;

/**
 * Projection for monthly income/expenditure totals.
 */
public record MonthlyAggregate(
        int year,
        int month,
        TransactionType type,
        BigDecimal totalAmount) {
}
