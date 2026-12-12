package com.finsight.dto;

import java.math.BigDecimal;

/**
 * Monthly income, expenditure, and net savings point.
 */
public record MonthlyTrendItem(
        String month,
        BigDecimal totalIncome,
        BigDecimal totalExpenditure,
        BigDecimal netSavings) {
}
