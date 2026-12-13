package com.finsight.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsight.config.FinSightProperties;
import com.finsight.service.BudgetPlanCandidate.AllocationCandidate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * {@link AiClient} implementation calling Groq's OpenAI-compatible chat completions API via {@link RestClient}.
 */
@Component
public class GroqClient implements AiClient {

    private final RestClient restClient;
    private final FinSightProperties properties;
    private final ObjectMapper strictMapper;

    public GroqClient(
            RestClient.Builder restClientBuilder,
            FinSightProperties properties,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.strictMapper = objectMapper.copy()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

        this.restClient = restClientBuilder
                .baseUrl(properties.getAi().getGroq().getBaseUrl())
                .build();
    }

    @Override
    public BudgetPlanCandidate generateBudget(BudgetPromptContext context) {
        String systemPrompt = """
                You are a financial planning assistant. Return ONLY valid JSON matching this schema:
                {"savingsTarget": number, "allocations": [{"categoryId": number, "amount": number}]}
                Do not include any extra fields or markdown.
                """;
        String userPrompt = buildBudgetPrompt(context);
        String content = callChatCompletions(systemPrompt, userPrompt);

        GroqBudgetDto dto = parseStrict(content, GroqBudgetDto.class);
        if (dto.savingsTarget() == null || dto.allocations() == null) {
            throw new AiClientException("Groq budget response missing required fields");
        }
        List<AllocationCandidate> allocations = dto.allocations().stream()
                .map(a -> {
                    if (a == null || a.categoryId() == null || a.amount() == null) {
                        throw new AiClientException("Groq allocation entry missing categoryId or amount");
                    }
                    return new AllocationCandidate(a.categoryId(), a.amount());
                })
                .toList();
        return new BudgetPlanCandidate(dto.savingsTarget(), allocations);
    }

    @Override
    public AiInsightsPayload generateInsights(InsightsPromptContext context) {
        String systemPrompt = """
                You are a financial analyst. Return ONLY valid JSON matching this schema:
                {"summary": string, "recommendations": [string], "anomalyExplanations": [string]}
                Do not include any extra fields or markdown.
                """;
        String userPrompt = buildInsightsPrompt(context);
        String content = callChatCompletions(systemPrompt, userPrompt);

        GroqInsightsDto dto = parseStrict(content, GroqInsightsDto.class);
        if (dto.summary() == null
                || dto.summary().isBlank()
                || dto.recommendations() == null
                || dto.anomalyExplanations() == null) {
            throw new AiClientException("Groq insights response missing required fields");
        }
        return new AiInsightsPayload(dto.summary(), dto.recommendations(), dto.anomalyExplanations());
    }

    private String callChatCompletions(String systemPrompt, String userPrompt) {
        String apiKey = properties.getAi().getGroq().getApiKey();
        if (apiKey == null || apiKey.isBlank() || apiKey.startsWith("your_")) {
            throw new AiClientException("Groq API key is not configured");
        }

        Map<String, Object> body = Map.of(
                "model", properties.getAi().getGroq().getModel(),
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));

        try {
            ChatCompletionResponse response = restClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ChatCompletionResponse.class);

            if (response == null
                    || response.choices() == null
                    || response.choices().isEmpty()
                    || response.choices().get(0).message() == null
                    || response.choices().get(0).message().content() == null) {
                throw new AiClientException("Groq returned an empty completion response");
            }
            return response.choices().get(0).message().content();
        } catch (RestClientException ex) {
            throw new AiClientException("Groq API call failed: " + ex.getMessage(), ex);
        }
    }

    private <T> T parseStrict(String json, Class<T> targetType) {
        try {
            return strictMapper.readValue(json, targetType);
        } catch (JsonProcessingException ex) {
            throw new AiClientException("Malformed JSON from Groq: " + ex.getMessage(), ex);
        }
    }

    private String buildBudgetPrompt(BudgetPromptContext context) {
        try {
            return strictMapper.writeValueAsString(context);
        } catch (JsonProcessingException ex) {
            throw new AiClientException("Failed to serialize budget prompt", ex);
        }
    }

    private String buildInsightsPrompt(InsightsPromptContext context) {
        try {
            return strictMapper.writeValueAsString(context);
        } catch (JsonProcessingException ex) {
            throw new AiClientException("Failed to serialize insights prompt", ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatCompletionResponse(List<Choice> choices) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        record Choice(Message message) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Message(String content) {
        }
    }

    record GroqBudgetDto(BigDecimal savingsTarget, List<GroqAllocationDto> allocations) {
        record GroqAllocationDto(Long categoryId, BigDecimal amount) {
        }
    }

    record GroqInsightsDto(
            String summary,
            List<String> recommendations,
            List<String> anomalyExplanations) {
    }
}
