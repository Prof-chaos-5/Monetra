package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.AuthResponse;
import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.dto.PagedResponse;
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
class TransactionAndCategoryIntegrationTest {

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
                new RegisterRequest("tx-test@example.com", "StrongPass123"),
                AuthResponse.class).getBody();
        authHeaders = new HttpHeaders();
        authHeaders.setBearerAuth(auth.token());
    }

    @Test
    void categoryAndTransactionCrudFiltersAndConflictWorkEndToEnd() {
        ResponseEntity<CategoryResponse> groceriesRes = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Groceries", TransactionType.EXPENSE), authHeaders),
                CategoryResponse.class);
        assertThat(groceriesRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long groceriesId = groceriesRes.getBody().id();

        ResponseEntity<CategoryResponse> salaryRes = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Salary", TransactionType.INCOME), authHeaders),
                CategoryResponse.class);
        assertThat(salaryRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long salaryId = salaryRes.getBody().id();

        ResponseEntity<String> duplicateRes = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("groceries", TransactionType.EXPENSE), authHeaders),
                String.class);
        assertThat(duplicateRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<TransactionResponse> tx1Res = restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("45.50"),
                        LocalDate.of(2026, 3, 10),
                        groceriesId,
                        "Card",
                        "Supermarket",
                        false), authHeaders),
                TransactionResponse.class);
        assertThat(tx1Res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long tx1Id = tx1Res.getBody().id();

        ResponseEntity<TransactionResponse> tx2Res = restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.INCOME,
                        new BigDecimal("3000.00"),
                        LocalDate.of(2026, 3, 1),
                        salaryId,
                        "Bank Transfer",
                        "Monthly salary",
                        true), authHeaders),
                TransactionResponse.class);
        assertThat(tx2Res.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<PagedResponse<TransactionResponse>> filteredRes = restTemplate.exchange(
                "/api/transactions?type=EXPENSE&categoryId={catId}&startDate=2026-03-05&endDate=2026-03-15&minAmount=20&maxAmount=100&page=0&size=10",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                new ParameterizedTypeReference<>() {},
                groceriesId);
        assertThat(filteredRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(filteredRes.getBody().totalElements()).isEqualTo(1);
        assertThat(filteredRes.getBody().content().get(0).id()).isEqualTo(tx1Id);

        ResponseEntity<TransactionResponse> getOneRes = restTemplate.exchange(
                "/api/transactions/{id}",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders),
                TransactionResponse.class,
                tx1Id);
        assertThat(getOneRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getOneRes.getBody().description()).isEqualTo("Supermarket");

        ResponseEntity<TransactionResponse> updateRes = restTemplate.exchange(
                "/api/transactions/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("52.25"),
                        LocalDate.of(2026, 3, 11),
                        groceriesId,
                        "Cash",
                        "Updated groceries",
                        false), authHeaders),
                TransactionResponse.class,
                tx1Id);
        assertThat(updateRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateRes.getBody().amount()).isEqualByComparingTo("52.25");

        ResponseEntity<String> deleteInUseRes = restTemplate.exchange(
                "/api/categories/{id}", HttpMethod.DELETE, new HttpEntity<>(authHeaders), String.class, groceriesId);
        assertThat(deleteInUseRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<Void> deleteTxRes = restTemplate.exchange(
                "/api/transactions/{id}", HttpMethod.DELETE, new HttpEntity<>(authHeaders), Void.class, tx1Id);
        assertThat(deleteTxRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<Void> deleteCatRes = restTemplate.exchange(
                "/api/categories/{id}", HttpMethod.DELETE, new HttpEntity<>(authHeaders), Void.class, groceriesId);
        assertThat(deleteCatRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void openApiSpecExposesAllEndpoints() {
        ResponseEntity<String> apiDocs = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(apiDocs.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiDocs.getBody()).contains("\"/api/auth/register\"");
        assertThat(apiDocs.getBody()).contains("\"/api/auth/login\"");
        assertThat(apiDocs.getBody()).contains("\"/api/categories\"");
        assertThat(apiDocs.getBody()).contains("\"/api/categories/{id}\"");
        assertThat(apiDocs.getBody()).contains("\"/api/transactions\"");
        assertThat(apiDocs.getBody()).contains("\"/api/transactions/{id}\"");
        assertThat(apiDocs.getBody()).contains("\"/api/savings-goals\"");
    }
}
