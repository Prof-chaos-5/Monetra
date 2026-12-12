package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.dto.PagedResponse;
import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.Category;
import com.finsight.entity.Transaction;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.TransactionSpecifications;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business operations for recording, querying, updating, and deleting transactions.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;

    public TransactionService(
            TransactionRepository transactionRepository,
            CategoryRepository categoryRepository) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<TransactionResponse> list(
            TransactionType type,
            Long categoryId,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            Pageable pageable) {
        Page<TransactionResponse> page = transactionRepository
                .findAll(
                        TransactionSpecifications.filterBy(
                                type, categoryId, startDate, endDate, minAmount, maxAmount),
                        pageable)
                .map(TransactionResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(Long id) {
        Transaction tx = transactionRepository.findWithCategoryById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        return TransactionResponse.from(tx);
    }

    @Transactional
    public TransactionResponse create(TransactionRequest request) {
        Category category = resolveAndValidateCategory(request.categoryId(), request.type());
        Transaction tx = new Transaction(
                request.type(),
                MoneyUtils.normalize(request.amount()),
                request.date(),
                category,
                request.paymentMethod().trim(),
                normalizeDescription(request.description()),
                request.fixed());
        return TransactionResponse.from(transactionRepository.save(tx));
    }

    @Transactional
    public TransactionResponse update(Long id, TransactionRequest request) {
        Transaction tx = transactionRepository.findWithCategoryById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        Category category = resolveAndValidateCategory(request.categoryId(), request.type());

        tx.setType(request.type());
        tx.setAmount(MoneyUtils.normalize(request.amount()));
        tx.setDate(request.date());
        tx.setCategory(category);
        tx.setPaymentMethod(request.paymentMethod().trim());
        tx.setDescription(normalizeDescription(request.description()));
        tx.setFixed(request.fixed());

        return TransactionResponse.from(transactionRepository.save(tx));
    }

    @Transactional
    public void delete(Long id) {
        if (!transactionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Transaction not found: " + id);
        }
        transactionRepository.deleteById(id);
    }

    private Category resolveAndValidateCategory(Long categoryId, TransactionType txType) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        if (category.getType() != txType) {
            throw new BadRequestException(
                    "Category type " + category.getType() + " does not match transaction type " + txType);
        }
        return category;
    }

    private String normalizeDescription(String description) {
        return description == null ? null : description.trim();
    }
}
