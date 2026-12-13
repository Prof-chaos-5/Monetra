package com.finsight.repository;

import com.finsight.entity.Transaction;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Transaction} entities.
 */
public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    boolean existsByCategoryIdAndUserId(Long categoryId, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = "category")
    Optional<Transaction> findWithCategoryByIdAndUserId(Long id, Long userId);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Transaction> findAll(Specification<Transaction> spec, Pageable pageable);

    @Query("""
            SELECT new com.finsight.repository.CategoryAggregate(
                t.category.id, t.category.name, t.type, COALESCE(SUM(t.amount), 0)
            )
            FROM Transaction t
            WHERE t.user.id = :userId AND t.date >= :startDate AND t.date <= :endDate
            GROUP BY t.category.id, t.category.name, t.type
            ORDER BY SUM(t.amount) DESC, t.category.name ASC
            """)
    List<CategoryAggregate> aggregateByCategory(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT new com.finsight.repository.MonthlyAggregate(
                YEAR(t.date), MONTH(t.date), t.type, COALESCE(SUM(t.amount), 0)
            )
            FROM Transaction t
            WHERE t.user.id = :userId AND t.date >= :startDate AND t.date <= :endDate
            GROUP BY YEAR(t.date), MONTH(t.date), t.type
            ORDER BY YEAR(t.date) ASC, MONTH(t.date) ASC
            """)
    List<MonthlyAggregate> aggregateByMonth(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
