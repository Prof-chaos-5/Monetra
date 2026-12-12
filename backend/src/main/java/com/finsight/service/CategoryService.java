package com.finsight.service;

import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.entity.Category;
import com.finsight.exception.ResourceConflictException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.repository.BudgetAllocationRepository;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages income and expense categories.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetAllocationRepository budgetAllocationRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            BudgetAllocationRepository budgetAllocationRepository) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetAllocationRepository = budgetAllocationRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        String trimmedName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ResourceConflictException("Category already exists: " + trimmedName);
        }
        Category saved = categoryRepository.save(new Category(trimmedName, request.type()));
        return CategoryResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        if (transactionRepository.existsByCategoryId(id) || budgetAllocationRepository.existsByCategoryId(id)) {
            throw new ResourceConflictException("Cannot delete category in use: " + id);
        }
        categoryRepository.delete(category);
    }
}
