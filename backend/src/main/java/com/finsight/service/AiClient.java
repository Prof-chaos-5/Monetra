package com.finsight.service;

/**
 * Abstraction over LLM providers so tests and fallback paths never require network access.
 */
public interface AiClient {

    BudgetPlanCandidate generateBudget(BudgetPromptContext context);

    AiInsightsPayload generateInsights(InsightsPromptContext context);
}
