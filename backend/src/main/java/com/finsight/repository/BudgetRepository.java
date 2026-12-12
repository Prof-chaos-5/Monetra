package com.finsight.repository;

import com.finsight.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Budget} entities.
 */
public interface BudgetRepository extends JpaRepository<Budget, Long> {
}
