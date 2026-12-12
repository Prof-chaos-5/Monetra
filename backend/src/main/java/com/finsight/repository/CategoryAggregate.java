package com.finsight.repository;

import com.finsight.entity.TransactionType;
import java.math.BigDecimal;

/**
 * Projection for category-level transaction totals.
 */
public record CategoryAggregate(
        Long categoryId,
        String categoryName,
        TransactionType type,
        BigDecimal totalAmount) {
}
