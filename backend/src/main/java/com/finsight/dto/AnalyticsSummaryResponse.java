package com.finsight.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Aggregated financial summary for a date range.
 */
public record AnalyticsSummaryResponse(
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalIncome,
        BigDecimal totalExpenditure,
        BigDecimal netSavings,
        BigDecimal savingsRatePercent,
        List<CategoryBreakdownItem> categoryBreakdown) {
}
