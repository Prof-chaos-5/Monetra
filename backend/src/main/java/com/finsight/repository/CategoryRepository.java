package com.finsight.repository;

import com.finsight.entity.Category;
import com.finsight.entity.TransactionType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Category} entities.
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByUserIdOrderByNameAsc(Long userId);

    Optional<Category> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);

    List<Category> findByUserIdAndTypeOrderByNameAsc(Long userId, TransactionType type);
}
