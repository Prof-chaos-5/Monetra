package com.finsight.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.CategoryBreakdownItem;
import com.finsight.dto.MonthlyTrendItem;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import com.finsight.security.JwtService;
import com.finsight.service.AnalyticsService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AnalyticsController.class)
@AutoConfigureMockMvc(addFilters = false)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void summaryReturnsAggregatedMetrics() throws Exception {
        AnalyticsSummaryResponse response = new AnalyticsSummaryResponse(
                LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 31),
                new BigDecimal("5000.00"),
                new BigDecimal("2000.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("60.00"),
                List.of(new CategoryBreakdownItem(
                        1L, "Groceries", TransactionType.EXPENSE,
                        new BigDecimal("500.00"), new BigDecimal("25.00"))));

        when(analyticsService.getSummary(any(), any())).thenReturn(response);

        mockMvc.perform(get("/api/analytics/summary")
                        .param("startDate", "2026-03-01")
                        .param("endDate", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(5000.00))
                .andExpect(jsonPath("$.totalExpenditure").value(2000.00))
                .andExpect(jsonPath("$.netSavings").value(3000.00))
                .andExpect(jsonPath("$.savingsRatePercent").value(60.00))
                .andExpect(jsonPath("$.categoryBreakdown[0].categoryName").value("Groceries"));
    }

    @Test
    void summaryReturns400WhenDateRangeInvalid() throws Exception {
        when(analyticsService.getSummary(any(), any()))
                .thenThrow(new BadRequestException("startDate must not be after endDate"));

        mockMvc.perform(get("/api/analytics/summary")
                        .param("startDate", "2026-04-01")
                        .param("endDate", "2026-03-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("startDate must not be after endDate"));
    }

    @Test
    void trendsReturnsMonthlyItems() throws Exception {
        when(analyticsService.getTrends(any(), any()))
                .thenReturn(List.of(new MonthlyTrendItem(
                        "2026-03",
                        new BigDecimal("5000.00"),
                        new BigDecimal("2000.00"),
                        new BigDecimal("3000.00"))));

        mockMvc.perform(get("/api/analytics/trends"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].month").value("2026-03"))
                .andExpect(jsonPath("$[0].netSavings").value(3000.00));
    }
}
