package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import com.finsight.entity.User;
import com.finsight.exception.ResourceConflictException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.repository.BudgetAllocationRepository;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private BudgetAllocationRepository budgetAllocationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private CategoryService categoryService;

    @BeforeEach
    void setUpUser() {
        when(currentUser.getUserId()).thenReturn(1L);
    }

    @Test
    void listAllReturnsSortedCategories() {
        Category groceries = category(1L, "Groceries", TransactionType.EXPENSE);
        Category salary = category(2L, "Salary", TransactionType.INCOME);
        when(categoryRepository.findByUserIdOrderByNameAsc(1L))
                .thenReturn(List.of(groceries, salary));

        List<CategoryResponse> result = categoryService.listAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Groceries");
        assertThat(result.get(1).name()).isEqualTo("Salary");
    }

    @Test
    void createTrimsNameAndSavesCategory() {
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Groceries")).thenReturn(false);
        when(userRepository.getReferenceById(1L)).thenReturn(new User("u@example.com", "hash"));
        when(categoryRepository.save(any(Category.class)))
                .thenAnswer(invocation -> {
                    Category saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 10L);
                    return saved;
                });

        CategoryResponse response =
                categoryService.create(new CreateCategoryRequest("  Groceries  ", TransactionType.EXPENSE));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("Groceries");
        assertThat(response.type()).isEqualTo(TransactionType.EXPENSE);
    }

    @Test
    void createThrowsConflictWhenNameExists() {
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Groceries")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(
                        new CreateCategoryRequest("Groceries", TransactionType.EXPENSE)))
                .isInstanceOf(ResourceConflictException.class);

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void deleteRemovesUnusedCategory() {
        Category category = category(5L, "Dining", TransactionType.EXPENSE);
        when(categoryRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategoryIdAndUserId(5L, 1L)).thenReturn(false);
        when(budgetAllocationRepository.existsByCategoryId(5L)).thenReturn(false);

        categoryService.delete(5L);

        verify(categoryRepository).delete(category);
    }

    @Test
    void deleteThrowsNotFoundWhenMissing() {
        when(categoryRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteThrowsConflictWhenUsedByTransaction() {
        Category category = category(5L, "Dining", TransactionType.EXPENSE);
        when(categoryRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategoryIdAndUserId(5L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(5L))
                .isInstanceOf(ResourceConflictException.class);

        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void deleteThrowsConflictWhenUsedByBudgetAllocation() {
        Category category = category(5L, "Dining", TransactionType.EXPENSE);
        when(categoryRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategoryIdAndUserId(5L, 1L)).thenReturn(false);
        when(budgetAllocationRepository.existsByCategoryId(5L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(5L))
                .isInstanceOf(ResourceConflictException.class);

        verify(categoryRepository, never()).delete(any());
    }

    private Category category(Long id, String name, TransactionType type) {
        Category c = new Category(name, type);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }
}
