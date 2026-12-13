package com.finsight.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finsight.dto.BudgetAllocationResponse;
import com.finsight.dto.BudgetResponse;
import com.finsight.entity.BudgetPeriod;
import com.finsight.entity.BudgetSource;
import com.finsight.exception.BadRequestException;
import com.finsight.security.JwtService;
import com.finsight.service.BudgetService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BudgetController.class)
@AutoConfigureMockMvc(addFilters = false)
class BudgetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BudgetService budgetService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void generateReturns201WhenValid() throws Exception {
        BudgetResponse response = new BudgetResponse(
                1L,
                BudgetPeriod.MONTHLY,
                LocalDate.of(2026, 4, 1),
                new BigDecimal("5000.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("4000.00"),
                BudgetSource.FALLBACK,
                Instant.now(),
                List.of(new BudgetAllocationResponse(10L, "Groceries", new BigDecimal("4000.00"))));

        when(budgetService.generate(any())).thenReturn(response);

        mockMvc.perform(post("/api/budgets/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "MONTHLY",
                                  "startDate": "2026-04-01",
                                  "totalIncome": 5000.00,
                                  "minimumSavingsTarget": 1000.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.totalAllocated").value(4000.00))
                .andExpect(jsonPath("$.allocations[0].categoryName").value("Groceries"));
    }

    @Test
    void generateReturns400WhenValidationFails() throws Exception {
        mockMvc.perform(post("/api/budgets/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": null,
                                  "startDate": null,
                                  "totalIncome": -10.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
    }

    @Test
    void generateReturns400WhenSavingsTargetExceedsIncome() throws Exception {
        when(budgetService.generate(any()))
                .thenThrow(new BadRequestException("Minimum savings target cannot exceed total income"));

        mockMvc.perform(post("/api/budgets/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "period": "MONTHLY",
                                  "startDate": "2026-04-01",
                                  "totalIncome": 500.00,
                                  "minimumSavingsTarget": 600.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Minimum savings target cannot exceed total income"));
    }

    @Test
    void listReturnsSavedBudgets() throws Exception {
        BudgetResponse item = new BudgetResponse(
                1L,
                BudgetPeriod.MONTHLY,
                LocalDate.of(2026, 4, 1),
                new BigDecimal("5000.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("4000.00"),
                BudgetSource.FALLBACK,
                Instant.now(),
                List.of());
        when(budgetService.listAll()).thenReturn(List.of(item));

        mockMvc.perform(get("/api/budgets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].source").value("FALLBACK"));
    }
}
