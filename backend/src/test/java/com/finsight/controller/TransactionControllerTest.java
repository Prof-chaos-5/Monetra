package com.finsight.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finsight.dto.PagedResponse;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.exception.ResourceNotFoundException;
import com.finsight.security.JwtService;
import com.finsight.service.TransactionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void listReturnsPagedTransactions() throws Exception {
        TransactionResponse item = new TransactionResponse(
                1L,
                TransactionType.EXPENSE,
                new BigDecimal("25.50"),
                LocalDate.of(2026, 3, 15),
                10L,
                "Groceries",
                "Card",
                "Milk & bread",
                false);
        PagedResponse<TransactionResponse> page = new PagedResponse<>(
                List.of(item), 0, 20, 1, 1, true, true);

        when(transactionService.list(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/transactions")
                        .param("type", "EXPENSE")
                        .param("categoryId", "10")
                        .param("startDate", "2026-03-01")
                        .param("endDate", "2026-03-31")
                        .param("minAmount", "10.00")
                        .param("maxAmount", "50.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].amount").value(25.50))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getByIdReturnsTransaction() throws Exception {
        TransactionResponse item = new TransactionResponse(
                1L,
                TransactionType.EXPENSE,
                new BigDecimal("25.50"),
                LocalDate.of(2026, 3, 15),
                10L,
                "Groceries",
                "Card",
                "Milk & bread",
                false);
        when(transactionService.getById(1L)).thenReturn(item);

        mockMvc.perform(get("/api/transactions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.categoryName").value("Groceries"));
    }

    @Test
    void createReturns201WhenValid() throws Exception {
        TransactionResponse created = new TransactionResponse(
                5L,
                TransactionType.EXPENSE,
                new BigDecimal("49.99"),
                LocalDate.of(2026, 3, 15),
                10L,
                "Groceries",
                "Card",
                "Supermarket",
                false);
        when(transactionService.create(any())).thenReturn(created);

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 49.99,
                                  "date": "2026-03-15",
                                  "categoryId": 10,
                                  "paymentMethod": "Card",
                                  "description": "Supermarket",
                                  "fixed": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.amount").value(49.99));
    }

    @Test
    void createReturns400WhenValidationFails() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 0.00,
                                  "date": null,
                                  "categoryId": 10,
                                  "paymentMethod": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
    }

    @Test
    void createReturns400WhenCategoryTypeMismatches() throws Exception {
        when(transactionService.create(any()))
                .thenThrow(new BadRequestException("Category type INCOME does not match transaction type EXPENSE"));

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 10.00,
                                  "date": "2026-03-15",
                                  "categoryId": 2,
                                  "paymentMethod": "Card",
                                  "fixed": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Category type INCOME does not match transaction type EXPENSE"));
    }

    @Test
    void updateReturns200WhenValid() throws Exception {
        TransactionResponse updated = new TransactionResponse(
                5L,
                TransactionType.EXPENSE,
                new BigDecimal("60.00"),
                LocalDate.of(2026, 3, 16),
                10L,
                "Groceries",
                "Cash",
                "Updated",
                true);
        when(transactionService.update(eq(5L), any())).thenReturn(updated);

        mockMvc.perform(put("/api/transactions/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 60.00,
                                  "date": "2026-03-16",
                                  "categoryId": 10,
                                  "paymentMethod": "Cash",
                                  "description": "Updated",
                                  "fixed": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(60.00))
                .andExpect(jsonPath("$.fixed").value(true));
    }

    @Test
    void deleteReturns204WhenFoundAnd404WhenMissing() throws Exception {
        mockMvc.perform(delete("/api/transactions/5"))
                .andExpect(status().isNoContent());

        doThrow(new ResourceNotFoundException("Transaction not found: 99"))
                .when(transactionService).delete(99L);

        mockMvc.perform(delete("/api/transactions/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
