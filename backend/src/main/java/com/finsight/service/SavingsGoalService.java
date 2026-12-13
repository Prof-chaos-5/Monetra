package com.finsight.service;

import com.finsight.config.MoneyUtils;
import com.finsight.dto.SavingsGoalRequest;
import com.finsight.dto.SavingsGoalResponse;
import com.finsight.entity.SavingsGoal;
import com.finsight.repository.SavingsGoalRepository;
import com.finsight.repository.UserRepository;
import com.finsight.security.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages user-owned savings goals.
 */
@Service
public class SavingsGoalService {

    private final SavingsGoalRepository savingsGoalRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public SavingsGoalService(
            SavingsGoalRepository savingsGoalRepository,
            UserRepository userRepository,
            CurrentUser currentUser) {
        this.savingsGoalRepository = savingsGoalRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> listAll() {
        return savingsGoalRepository.findAllByUserIdOrderByTargetDateAsc(currentUser.getUserId())
                .stream()
                .map(SavingsGoalResponse::from)
                .toList();
    }

    @Transactional
    public SavingsGoalResponse create(SavingsGoalRequest request) {
        Long userId = currentUser.getUserId();
        SavingsGoal goal = new SavingsGoal(
                request.name().trim(),
                MoneyUtils.normalize(request.targetAmount()),
                MoneyUtils.normalize(request.monthlyContribution()),
                request.targetDate());
        goal.setUser(userRepository.getReferenceById(userId));
        return SavingsGoalResponse.from(savingsGoalRepository.save(goal));
    }
}
