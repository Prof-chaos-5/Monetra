package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.AuthResponse;
import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.dto.MonthlyTrendItem;
import com.finsight.dto.RegisterRequest;
import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.TransactionType;
import com.finsight.repository.BudgetRepository;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.SavingsGoalRepository;
import com.finsight.repository.TransactionRepository;
import com.finsight.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AnalyticsIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private SavingsGoalRepository savingsGoalRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    private HttpHeaders authHeaders;

    @BeforeEach
    void cleanDatabaseAndRegisterUser() {
        budgetRepository.deleteAll();
        transactionRepository.deleteAll();
        savingsGoalRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        AuthResponse auth = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest("analytics-test@example.com", "StrongPass123"),
                AuthResponse.class).getBody();
        authHeaders = new HttpHeaders();
        authHeaders.setBearerAuth(auth.token());
    }

    @Test
    void summaryAndTrendsAggregateTransactionsInPostgres() {
        Long salaryId = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Salary", TransactionType.INCOME), authHeaders),
                CategoryResponse.class).getBody().id();
        Long groceriesId = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Groceries", TransactionType.EXPENSE), authHeaders),
                CategoryResponse.class).getBody().id();

        restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.INCOME,
                        new BigDecimal("4000.00"),
                        LocalDate.of(2026, 3, 1),
                        salaryId,
                        "Bank Transfer",
                        "Salary",
                        true), authHeaders),
                TransactionResponse.class);
        restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("1000.00"),
                        LocalDate.of(2026, 3, 10),
                        groceriesId,
                        "Card",
                        "Food",
                        false), authHeaders),
                TransactionResponse.class);

        ResponseEntity<AnalyticsSummaryResponse> summaryRes = restTemplate.exchange(
                "/api/analytics/summary?startDate=2026-03-01&endDate=2026-03-31",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                AnalyticsSummaryResponse.class);
        assertThat(summaryRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryRes.getBody().totalIncome()).isEqualByComparingTo("4000.00");
        assertThat(summaryRes.getBody().totalExpenditure()).isEqualByComparingTo("1000.00");
        assertThat(summaryRes.getBody().netSavings()).isEqualByComparingTo("3000.00");
        assertThat(summaryRes.getBody().savingsRatePercent()).isEqualByComparingTo("75.00");
        assertThat(summaryRes.getBody().categoryBreakdown()).hasSize(2);

        ResponseEntity<List<MonthlyTrendItem>> trendsRes = restTemplate.exchange(
                "/api/analytics/trends",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                new ParameterizedTypeReference<>() {});
        assertThat(trendsRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(trendsRes.getBody()).hasSize(1);
        assertThat(trendsRes.getBody().get(0).month()).isEqualTo("2026-03");
        assertThat(trendsRes.getBody().get(0).netSavings()).isEqualByComparingTo("3000.00");
    }
}
