package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.Category;
import com.finsight.entity.Transaction;
import com.finsight.entity.TransactionType;
import com.finsight.entity.User;
import com.finsight.exception.BadRequestException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private TransactionService transactionService;

    @BeforeEach
    void setUpUser() {
        when(currentUser.getUserId()).thenReturn(1L);
    }

    @Test
    void createNormalizesAmountAndSavesTransaction() {
        Category groceries = category(1L, "Groceries", TransactionType.EXPENSE);
        when(categoryRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(groceries));
        when(userRepository.getReferenceById(1L)).thenReturn(new User("u@example.com", "hash"));
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {
                    Transaction tx = invocation.getArgument(0);
                    ReflectionTestUtils.setField(tx, "id", 100L);
                    return tx;
                });

        TransactionRequest request = new TransactionRequest(
                TransactionType.EXPENSE,
                new BigDecimal("42.5"),
                LocalDate.of(2026, 3, 15),
                1L,
                "  Card  ",
                "  Weekly groceries  ",
                false);

        TransactionResponse response = transactionService.create(request);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.amount()).isEqualByComparingTo("42.50");
        assertThat(response.amount().scale()).isEqualTo(2);
        assertThat(response.paymentMethod()).isEqualTo("Card");
        assertThat(response.description()).isEqualTo("Weekly groceries");
        assertThat(response.categoryName()).isEqualTo("Groceries");
    }

    @Test
    void createThrowsBadRequestWhenCategoryTypeMismatches() {
        Category salary = category(2L, "Salary", TransactionType.INCOME);
        when(categoryRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(salary));

        TransactionRequest request = new TransactionRequest(
                TransactionType.EXPENSE,
                new BigDecimal("50.00"),
                LocalDate.of(2026, 3, 15),
                2L,
                "Card",
                null,
                false);

        assertThatThrownBy(() -> transactionService.create(request))
                .isInstanceOf(BadRequestException.class);

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void createThrowsNotFoundWhenCategoryMissing() {
        when(categoryRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        TransactionRequest request = new TransactionRequest(
                TransactionType.EXPENSE,
                new BigDecimal("50.00"),
                LocalDate.of(2026, 3, 15),
                999L,
                "Card",
                null,
                false);

        assertThatThrownBy(() -> transactionService.create(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateModifiesExistingTransaction() {
        Category oldCat = category(1L, "Groceries", TransactionType.EXPENSE);
        Category newCat = category(2L, "Dining", TransactionType.EXPENSE);
        Transaction existing = new Transaction(
                TransactionType.EXPENSE,
                new BigDecimal("20.00"),
                LocalDate.of(2026, 3, 10),
                oldCat,
                "Cash",
                "Old",
                false);
        ReflectionTestUtils.setField(existing, "id", 10L);

        when(transactionRepository.findWithCategoryByIdAndUserId(10L, 1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(newCat));
        when(transactionRepository.save(existing)).thenReturn(existing);

        TransactionRequest update = new TransactionRequest(
                TransactionType.EXPENSE,
                new BigDecimal("35.12"),
                LocalDate.of(2026, 3, 12),
                2L,
                "Debit",
                "Dinner",
                true);

        TransactionResponse response = transactionService.update(10L, update);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.amount()).isEqualByComparingTo("35.12");
        assertThat(response.categoryId()).isEqualTo(2L);
        assertThat(response.categoryName()).isEqualTo("Dining");
        assertThat(response.fixed()).isTrue();
    }

    @Test
    void getByIdThrowsNotFoundWhenMissing() {
        when(transactionRepository.findWithCategoryByIdAndUserId(77L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getById(77L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteThrowsNotFoundWhenMissing() {
        when(transactionRepository.existsByIdAndUserId(88L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> transactionService.delete(88L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(transactionRepository, never()).deleteById(any());
    }

    private Category category(Long id, String name, TransactionType type) {
        Category c = new Category(name, type);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }
}
