package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.AuthResponse;
import com.finsight.dto.BudgetResponse;
import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.dto.GenerateBudgetRequest;
import com.finsight.dto.RegisterRequest;
import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.BudgetPeriod;
import com.finsight.entity.BudgetSource;
import com.finsight.entity.TransactionType;
import com.finsight.repository.BudgetRepository;
import com.finsight.repository.CategoryRepository;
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
class BudgetIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private BudgetRepository budgetRepository;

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
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        AuthResponse auth = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest("budget-test@example.com", "StrongPass123"),
                AuthResponse.class).getBody();
        authHeaders = new HttpHeaders();
        authHeaders.setBearerAuth(auth.token());
    }

    @Test
    void generateAndListBudgetsUsingFallbackInPostgres() {
        Long rentId = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Rent", TransactionType.EXPENSE), authHeaders),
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
                        TransactionType.EXPENSE,
                        new BigDecimal("1500.00"),
                        LocalDate.of(2026, 3, 1),
                        rentId,
                        "Bank Transfer",
                        "March rent",
                        true), authHeaders),
                TransactionResponse.class);
        restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("500.00"),
                        LocalDate.of(2026, 3, 10),
                        groceriesId,
                        "Card",
                        "March groceries",
                        false), authHeaders),
                TransactionResponse.class);

        ResponseEntity<BudgetResponse> generateRes = restTemplate.exchange(
                "/api/budgets/generate",
                HttpMethod.POST,
                new HttpEntity<>(new GenerateBudgetRequest(
                        BudgetPeriod.MONTHLY,
                        LocalDate.of(2026, 4, 1),
                        new BigDecimal("4000.00"),
                        new BigDecimal("800.00")), authHeaders),
                BudgetResponse.class);

        assertThat(generateRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        BudgetResponse created = generateRes.getBody();
        assertThat(created).isNotNull();
        assertThat(created.source()).isEqualTo(BudgetSource.FALLBACK);
        assertThat(created.savingsTarget()).isEqualByComparingTo("800.00");
        assertThat(created.totalAllocated()).isEqualByComparingTo("3200.00");
        assertThat(created.allocations()).hasSize(2);

        ResponseEntity<List<BudgetResponse>> listRes = restTemplate.exchange(
                "/api/budgets",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                new ParameterizedTypeReference<>() {});
        assertThat(listRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listRes.getBody()).hasSize(1);
        assertThat(listRes.getBody().get(0).id()).isEqualTo(created.id());
        assertThat(listRes.getBody().get(0).allocations()).hasSize(2);
    }
}
