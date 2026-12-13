package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.AuthResponse;
import com.finsight.dto.BudgetResponse;
import com.finsight.dto.CategoryResponse;
import com.finsight.dto.LoginRequest;
import com.finsight.dto.PagedResponse;
import com.finsight.dto.TransactionResponse;
import java.util.List;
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
class DemoSeedIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void seededDemoUserCanLoginAndReadSeededData() {
        ResponseEntity<AuthResponse> loginRes = restTemplate.postForEntity(
                "/api/auth/login",
                new LoginRequest("demo@finsight.dev", "DemoPass123!"),
                AuthResponse.class);
        assertThat(loginRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loginRes.getBody().token()).isNotBlank();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(loginRes.getBody().token());

        ResponseEntity<List<CategoryResponse>> categories = restTemplate.exchange(
                "/api/categories",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {});
        assertThat(categories.getBody()).hasSize(5);

        ResponseEntity<PagedResponse<TransactionResponse>> transactions = restTemplate.exchange(
                "/api/transactions?size=50",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {});
        assertThat(transactions.getBody().totalElements()).isEqualTo(15);

        ResponseEntity<AnalyticsSummaryResponse> summary = restTemplate.exchange(
                "/api/analytics/summary",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                AnalyticsSummaryResponse.class);
        assertThat(summary.getBody().totalIncome()).isEqualByComparingTo("14400.00");

        ResponseEntity<List<BudgetResponse>> budgets = restTemplate.exchange(
                "/api/budgets",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {});
        assertThat(budgets.getBody()).hasSize(1);
        assertThat(budgets.getBody().get(0).allocations()).hasSize(4);
    }
}
