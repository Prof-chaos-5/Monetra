package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.dto.PagedResponse;
import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.TransactionType;
import com.finsight.repository.CategoryRepository;
import com.finsight.repository.TransactionRepository;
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
    private TransactionRepository transactionRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @BeforeEach
    void cleanDatabase() {
        transactionRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void categoryAndTransactionCrudFiltersAndConflictWorkEndToEnd() {
        // Create categories
        ResponseEntity<CategoryResponse> groceriesRes = restTemplate.postForEntity(
                "/api/categories",
                new CreateCategoryRequest("Groceries", TransactionType.EXPENSE),
                CategoryResponse.class);
        assertThat(groceriesRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long groceriesId = groceriesRes.getBody().id();

        ResponseEntity<CategoryResponse> salaryRes = restTemplate.postForEntity(
                "/api/categories",
                new CreateCategoryRequest("Salary", TransactionType.INCOME),
                CategoryResponse.class);
        assertThat(salaryRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long salaryId = salaryRes.getBody().id();

        // Duplicate category returns 409
        ResponseEntity<String> duplicateRes = restTemplate.postForEntity(
                "/api/categories",
                new CreateCategoryRequest("groceries", TransactionType.EXPENSE),
                String.class);
        assertThat(duplicateRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Create transactions
        ResponseEntity<TransactionResponse> tx1Res = restTemplate.postForEntity(
                "/api/transactions",
                new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("45.50"),
                        LocalDate.of(2026, 3, 10),
                        groceriesId,
                        "Card",
                        "Supermarket",
                        false),
                TransactionResponse.class);
        assertThat(tx1Res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long tx1Id = tx1Res.getBody().id();

        ResponseEntity<TransactionResponse> tx2Res = restTemplate.postForEntity(
                "/api/transactions",
                new TransactionRequest(
                        TransactionType.INCOME,
                        new BigDecimal("3000.00"),
                        LocalDate.of(2026, 3, 1),
                        salaryId,
                        "Bank Transfer",
                        "Monthly salary",
                        true),
                TransactionResponse.class);
        assertThat(tx2Res.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Filter by type, category, date range, and amount
        ResponseEntity<PagedResponse<TransactionResponse>> filteredRes = restTemplate.exchange(
                "/api/transactions?type=EXPENSE&categoryId={catId}&startDate=2026-03-05&endDate=2026-03-15&minAmount=20&maxAmount=100&page=0&size=10",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {},
                groceriesId);
        assertThat(filteredRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(filteredRes.getBody().totalElements()).isEqualTo(1);
        assertThat(filteredRes.getBody().content().get(0).id()).isEqualTo(tx1Id);

        // Get by ID
        ResponseEntity<TransactionResponse> getOneRes = restTemplate.getForEntity(
                "/api/transactions/{id}", TransactionResponse.class, tx1Id);
        assertThat(getOneRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getOneRes.getBody().description()).isEqualTo("Supermarket");

        // Update transaction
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
                        false)),
                TransactionResponse.class,
                tx1Id);
        assertThat(updateRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateRes.getBody().amount()).isEqualByComparingTo("52.25");

        // Deleting category in use returns 409
        ResponseEntity<String> deleteInUseRes = restTemplate.exchange(
                "/api/categories/{id}", HttpMethod.DELETE, null, String.class, groceriesId);
        assertThat(deleteInUseRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Delete transaction, then category can be deleted
        ResponseEntity<Void> deleteTxRes = restTemplate.exchange(
                "/api/transactions/{id}", HttpMethod.DELETE, null, Void.class, tx1Id);
        assertThat(deleteTxRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<Void> deleteCatRes = restTemplate.exchange(
                "/api/categories/{id}", HttpMethod.DELETE, null, Void.class, groceriesId);
        assertThat(deleteCatRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void openApiSpecExposesAllPhase2Endpoints() {
        ResponseEntity<String> apiDocs = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(apiDocs.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiDocs.getBody()).contains("\"/api/categories\"");
        assertThat(apiDocs.getBody()).contains("\"/api/categories/{id}\"");
        assertThat(apiDocs.getBody()).contains("\"/api/transactions\"");
        assertThat(apiDocs.getBody()).contains("\"/api/transactions/{id}\"");
    }
}
