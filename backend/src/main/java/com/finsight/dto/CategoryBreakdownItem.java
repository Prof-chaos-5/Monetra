package com.finsight.dto;

import com.finsight.entity.TransactionType;
import java.math.BigDecimal;

/**
 * Per-category spending or income breakdown entry.
 */
public record CategoryBreakdownItem(
        Long categoryId,
        String categoryName,
        TransactionType type,
        BigDecimal totalAmount,
        BigDecimal percentageOfTypeTotal) {
}
