package com.finsight.dto;

import com.finsight.entity.Transaction;
import com.finsight.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Response representation of a transaction.
 */
public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        LocalDate date,
        Long categoryId,
        String categoryName,
        String paymentMethod,
        String description,
        boolean fixed) {

    public static TransactionResponse from(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getType(),
                tx.getAmount(),
                tx.getDate(),
                tx.getCategory().getId(),
                tx.getCategory().getName(),
                tx.getPaymentMethod(),
                tx.getDescription(),
                tx.isFixed());
    }
}
