package com.finsight.repository;

import com.finsight.entity.Budget;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Budget} entities.
 */
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @EntityGraph(attributePaths = {"allocations", "allocations.category"})
    List<Budget> findAllByUserIdOrderByCreatedAtDesc(Long userId);
}
