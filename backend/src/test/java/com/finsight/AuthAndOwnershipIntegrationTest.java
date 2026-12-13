package com.finsight;

import static org.assertj.core.api.Assertions.assertThat;

import com.finsight.dto.AuthResponse;
import com.finsight.dto.BudgetResponse;
import com.finsight.dto.CategoryResponse;
import com.finsight.dto.CreateCategoryRequest;
import com.finsight.dto.GenerateBudgetRequest;
import com.finsight.dto.LoginRequest;
import com.finsight.dto.PagedResponse;
import com.finsight.dto.RegisterRequest;
import com.finsight.dto.SavingsGoalRequest;
import com.finsight.dto.SavingsGoalResponse;
import com.finsight.dto.TransactionRequest;
import com.finsight.dto.TransactionResponse;
import com.finsight.entity.BudgetPeriod;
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
class AuthAndOwnershipIntegrationTest {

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
    private SavingsGoalRepository savingsGoalRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        budgetRepository.deleteAll();
        transactionRepository.deleteAll();
        savingsGoalRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void unauthenticatedRequestsAreRejectedWith401() {
        ResponseEntity<String> txRes = restTemplate.getForEntity("/api/transactions", String.class);
        assertThat(txRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<String> catRes = restTemplate.getForEntity("/api/categories", String.class);
        assertThat(catRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<String> budgetRes = restTemplate.getForEntity("/api/budgets", String.class);
        assertThat(budgetRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void registerAndLoginVerifyCredentialsAndEnforceUniqueEmail() {
        ResponseEntity<AuthResponse> regRes = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest("alice@example.com", "StrongPass123"),
                AuthResponse.class);
        assertThat(regRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(regRes.getBody().token()).isNotBlank();

        ResponseEntity<String> dupRes = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest("ALICE@example.com", "StrongPass123"),
                String.class);
        assertThat(dupRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<AuthResponse> loginOk = restTemplate.postForEntity(
                "/api/auth/login",
                new LoginRequest("alice@example.com", "StrongPass123"),
                AuthResponse.class);
        assertThat(loginOk.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loginOk.getBody().token()).isNotBlank();

        ResponseEntity<String> loginBad = restTemplate.postForEntity(
                "/api/auth/login",
                new LoginRequest("alice@example.com", "WrongPass123"),
                String.class);
        assertThat(loginBad.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void crossUserAccessIsBlockedAndScopedPerUser() {
        HttpHeaders aliceHeaders = registerAndGetHeaders("alice@example.com");
        HttpHeaders bobHeaders = registerAndGetHeaders("bob@example.com");

        // Alice creates category, transaction, savings goal, and budget
        Long aliceCategoryId = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Groceries", TransactionType.EXPENSE), aliceHeaders),
                CategoryResponse.class).getBody().id();

        Long aliceTxId = restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("99.50"),
                        LocalDate.of(2026, 3, 15),
                        aliceCategoryId,
                        "Card",
                        "Alice food",
                        false), aliceHeaders),
                TransactionResponse.class).getBody().id();

        restTemplate.exchange(
                "/api/savings-goals",
                HttpMethod.POST,
                new HttpEntity<>(new SavingsGoalRequest(
                        "Emergency Fund",
                        new BigDecimal("5000.00"),
                        new BigDecimal("500.00"),
                        LocalDate.of(2027, 1, 1)), aliceHeaders),
                SavingsGoalResponse.class);

        restTemplate.exchange(
                "/api/budgets/generate",
                HttpMethod.POST,
                new HttpEntity<>(new GenerateBudgetRequest(
                        BudgetPeriod.MONTHLY,
                        LocalDate.of(2026, 4, 1),
                        new BigDecimal("3000.00"),
                        new BigDecimal("500.00")), aliceHeaders),
                BudgetResponse.class);

        // Bob can create his own "Groceries" category without colliding with Alice
        ResponseEntity<CategoryResponse> bobCatRes = restTemplate.exchange(
                "/api/categories",
                HttpMethod.POST,
                new HttpEntity<>(new CreateCategoryRequest("Groceries", TransactionType.EXPENSE), bobHeaders),
                CategoryResponse.class);
        assertThat(bobCatRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Bob's lists do not contain Alice's records
        ResponseEntity<PagedResponse<TransactionResponse>> bobTxs = restTemplate.exchange(
                "/api/transactions",
                HttpMethod.GET,
                new HttpEntity<>(bobHeaders),
                new ParameterizedTypeReference<>() {});
        assertThat(bobTxs.getBody().totalElements()).isZero();

        ResponseEntity<List<BudgetResponse>> bobBudgets = restTemplate.exchange(
                "/api/budgets",
                HttpMethod.GET,
                new HttpEntity<>(bobHeaders),
                new ParameterizedTypeReference<>() {});
        assertThat(bobBudgets.getBody()).isEmpty();

        ResponseEntity<List<SavingsGoalResponse>> bobGoals = restTemplate.exchange(
                "/api/savings-goals",
                HttpMethod.GET,
                new HttpEntity<>(bobHeaders),
                new ParameterizedTypeReference<>() {});
        assertThat(bobGoals.getBody()).isEmpty();

        // Cross-user direct ID access returns 404
        assertThat(restTemplate.exchange(
                "/api/transactions/{id}", HttpMethod.GET, new HttpEntity<>(bobHeaders), String.class, aliceTxId)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/transactions/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("10.00"),
                        LocalDate.of(2026, 3, 15),
                        bobCatRes.getBody().id(),
                        "Cash",
                        "Hijack",
                        false), bobHeaders),
                String.class,
                aliceTxId).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/transactions/{id}", HttpMethod.DELETE, new HttpEntity<>(bobHeaders), String.class, aliceTxId)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/categories/{id}", HttpMethod.DELETE, new HttpEntity<>(bobHeaders), String.class, aliceCategoryId)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // Bob cannot create a transaction referencing Alice's category
        assertThat(restTemplate.exchange(
                "/api/transactions",
                HttpMethod.POST,
                new HttpEntity<>(new TransactionRequest(
                        TransactionType.EXPENSE,
                        new BigDecimal("15.00"),
                        LocalDate.of(2026, 3, 15),
                        aliceCategoryId,
                        "Card",
                        "Cross-user category",
                        false), bobHeaders),
                String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private HttpHeaders registerAndGetHeaders(String email) {
        AuthResponse auth = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest(email, "StrongPass123"),
                AuthResponse.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(auth.token());
        return headers;
    }
}
