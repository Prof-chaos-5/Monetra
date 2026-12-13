package com.finsight.controller;

import com.finsight.dto.SavingsGoalRequest;
import com.finsight.dto.SavingsGoalResponse;
import com.finsight.service.SavingsGoalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for user savings goals.
 */
@RestController
@RequestMapping("/api/savings-goals")
@Tag(name = "Savings Goals", description = "List and create savings goals")
public class SavingsGoalController {

    private final SavingsGoalService savingsGoalService;

    public SavingsGoalController(SavingsGoalService savingsGoalService) {
        this.savingsGoalService = savingsGoalService;
    }

    @GetMapping
    @Operation(summary = "List savings goals")
    public List<SavingsGoalResponse> list() {
        return savingsGoalService.listAll();
    }

    @PostMapping
    @Operation(summary = "Create a savings goal")
    public ResponseEntity<SavingsGoalResponse> create(@Valid @RequestBody SavingsGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(savingsGoalService.create(request));
    }
}
