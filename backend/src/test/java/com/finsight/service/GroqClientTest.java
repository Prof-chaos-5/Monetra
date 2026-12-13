package com.finsight.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsight.config.FinSightProperties;
import com.finsight.entity.BudgetPeriod;
import com.finsight.service.BudgetPromptContext.CategoryInput;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GroqClientTest {

    private MockRestServiceServer server;
    private GroqClient groqClient;
    private FinSightProperties properties;

    @BeforeEach
    void setUp() {
        properties = new FinSightProperties();
        properties.getAi().getGroq().setBaseUrl("https://api.groq.com/openai/v1");
        properties.getAi().getGroq().setApiKey("test-groq-key");
        properties.getAi().getGroq().setModel("llama-3.3-70b-versatile");

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        groqClient = new GroqClient(builder, properties, new ObjectMapper());
    }

    @Test
    void generateBudgetParsesValidResponse() {
        String groqBody = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"savingsTarget\\": 1000.00, \\"allocations\\": [{\\"categoryId\\": 1, \\"amount\\": 2000.00}]}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(groqBody, MediaType.APPLICATION_JSON));

        BudgetPlanCandidate result = groqClient.generateBudget(sampleContext());

        assertThat(result.savingsTarget()).isEqualByComparingTo("1000.00");
        assertThat(result.allocations()).hasSize(1);
        assertThat(result.allocations().get(0).categoryId()).isEqualTo(1L);
        assertThat(result.allocations().get(0).amount()).isEqualByComparingTo("2000.00");
        server.verify();
    }

    @Test
    void generateBudgetRejectsMalformedJson() {
        String groqBody = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{not valid json"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqBody, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class)
                .hasMessageContaining("Malformed JSON");
    }

    @Test
    void generateBudgetRejectsUnknownFields() {
        String groqBody = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"savingsTarget\\": 1000.00, \\"extraField\\": 123, \\"allocations\\": []}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqBody, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class);
    }

    @Test
    void generateBudgetThrowsOn429RateLimit() {
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class);
    }

    @Test
    void generateBudgetThrowsOn500ServerError() {
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class);
    }

    @Test
    void generateBudgetThrowsOnTimeout() {
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(request -> {
                    throw new SocketTimeoutException("Read timed out");
                });

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class);
    }

    @Test
    void generateBudgetThrowsWhenApiKeyBlank() {
        properties.getAi().getGroq().setApiKey("");

        assertThatThrownBy(() -> groqClient.generateBudget(sampleContext()))
                .isInstanceOf(AiClientException.class)
                .hasMessageContaining("not configured");
    }

    private BudgetPromptContext sampleContext() {
        return new BudgetPromptContext(
                BudgetPeriod.MONTHLY,
                new BigDecimal("3000.00"),
                new BigDecimal("500.00"),
                List.of(new CategoryInput(1L, "Rent", new BigDecimal("1500.00"))),
                List.of());
    }
}
