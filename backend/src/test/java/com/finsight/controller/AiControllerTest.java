package com.finsight.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finsight.dto.InsightsResponse;
import com.finsight.entity.BudgetSource;
import com.finsight.exception.BadRequestException;
import com.finsight.security.JwtService;
import com.finsight.service.InsightsService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AiController.class)
@AutoConfigureMockMvc(addFilters = false)
class AiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InsightsService insightsService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void insightsReturns400WhenConsentMissingOrFalse() throws Exception {
        when(insightsService.generateInsights(any()))
                .thenThrow(new BadRequestException("Explicit consent is required to generate AI insights"));

        mockMvc.perform(post("/api/ai/insights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consent": false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Explicit consent is required to generate AI insights"));
    }

    @Test
    void insightsReturns200WhenConsentProvided() throws Exception {
        InsightsResponse response = new InsightsResponse(
                BudgetSource.FALLBACK,
                "Total income: 3000.00",
                List.of("Review top expense category"),
                List.of(),
                List.of());
        when(insightsService.generateInsights(any())).thenReturn(response);

        mockMvc.perform(post("/api/ai/insights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consent": true, "startDate": "2026-03-01", "endDate": "2026-03-31"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.summary").value("Total income: 3000.00"));
    }
}
