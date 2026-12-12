package com.finsight.repository;

import com.finsight.entity.BudgetAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link BudgetAllocation} entities.
 */
public interface BudgetAllocationRepository extends JpaRepository<BudgetAllocation, Long> {

    boolean existsByCategoryId(Long categoryId);
}
