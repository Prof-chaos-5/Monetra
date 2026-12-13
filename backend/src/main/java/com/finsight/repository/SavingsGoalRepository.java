package com.finsight.repository;

import com.finsight.entity.SavingsGoal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link SavingsGoal} entities.
 */
public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    List<SavingsGoal> findAllByUserIdOrderByTargetDateAsc(Long userId);
}
