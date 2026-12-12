package com.finsight.controller;

import com.finsight.dto.BudgetResponse;
import com.finsight.dto.GenerateBudgetRequest;
import com.finsight.service.BudgetService;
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
 * REST endpoints for generating and listing budgets.
 */
@RestController
@RequestMapping("/api/budgets")
@Tag(name = "Budgets", description = "Generate and inspect budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @PostMapping("/generate")
    @Operation(summary = "Generate and save a budget using the deterministic fallback")
    public ResponseEntity<BudgetResponse> generate(@Valid @RequestBody GenerateBudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(budgetService.generate(request));
    }

    @GetMapping
    @Operation(summary = "List saved budgets")
    public List<BudgetResponse> list() {
        return budgetService.listAll();
    }
}
