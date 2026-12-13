package com.finsight.service;

import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.entity.Category;
import com.finsight.entity.User;
import com.finsight.exception.ResourceConflictException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.repository.BudgetAllocationRepository;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages income and expense categories scoped to the authenticated user.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetAllocationRepository budgetAllocationRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public CategoryService(
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            BudgetAllocationRepository budgetAllocationRepository,
            UserRepository userRepository,
            CurrentUser currentUser) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetAllocationRepository = budgetAllocationRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        return categoryRepository.findByUserIdOrderByNameAsc(currentUser.getUserId()).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        Long userId = currentUser.getUserId();
        String trimmedName = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCase(userId, trimmedName)) {
            throw new ResourceConflictException("Category already exists: " + trimmedName);
        }
        User owner = userRepository.getReferenceById(userId);
        Category saved = categoryRepository.save(new Category(trimmedName, request.type(), owner));
        return CategoryResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Long userId = currentUser.getUserId();
        Category category = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        if (transactionRepository.existsByCategoryIdAndUserId(id, userId)
                || budgetAllocationRepository.existsByCategoryId(id)) {
            throw new ResourceConflictException("Cannot delete category in use: " + id);
        }
        categoryRepository.delete(category);
    }
}
