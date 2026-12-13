package com.finsight.service;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.AnomalyItem;
import com.finsight.dto.CategoryBreakdownItem;
import com.finsight.dto.InsightsRequest;
import com.finsight.dto.InsightsResponse;
import com.finsight.entity.BudgetSource;
import com.finsight.entity.TransactionType;
import com.finsight.exception.BadRequestException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates financial insights with explicit consent check, Java anomaly detection, and AI fallback.
 */
@Service
public class InsightsService {

    private static final Logger log = LoggerFactory.getLogger(InsightsService.class);
    private static final int MAX_AI_ATTEMPTS = 2;

    private final AnalyticsService analyticsService;
    private final AnomalyService anomalyService;
    private final AiClient aiClient;

    public InsightsService(
            AnalyticsService analyticsService,
            AnomalyService anomalyService,
            AiClient aiClient) {
        this.analyticsService = analyticsService;
        this.anomalyService = anomalyService;
        this.aiClient = aiClient;
    }

    @Transactional(readOnly = true)
    public InsightsResponse generateInsights(InsightsRequest request) {
        if (request == null || !request.consent()) {
            throw new BadRequestException("Explicit consent is required to generate AI insights");
        }

        AnalyticsSummaryResponse summary =
                analyticsService.getSummary(request.startDate(), request.endDate());
        List<AnomalyItem> anomalies =
                anomalyService.detectAnomalies(request.startDate(), request.endDate());

        InsightsPromptContext context = new InsightsPromptContext(summary, anomalies);
        AiInsightsPayload aiPayload = tryAiWithRetry(context);

        if (aiPayload != null) {
            return new InsightsResponse(
                    BudgetSource.AI,
                    aiPayload.summary(),
                    aiPayload.recommendations(),
                    aiPayload.anomalyExplanations(),
                    anomalies);
        }

        AiInsightsPayload fallback = buildFallback(summary, anomalies);
        return new InsightsResponse(
                BudgetSource.FALLBACK,
                fallback.summary(),
                fallback.recommendations(),
                fallback.anomalyExplanations(),
                anomalies);
    }

    private AiInsightsPayload tryAiWithRetry(InsightsPromptContext context) {
        for (int attempt = 1; attempt <= MAX_AI_ATTEMPTS; attempt++) {
            try {
                return aiClient.generateInsights(context);
            } catch (RuntimeException ex) {
                log.warn("AI insights generation failed on attempt {}: {}", attempt, ex.getMessage());
            }
        }
        return null;
    }

    private AiInsightsPayload buildFallback(
            AnalyticsSummaryResponse summary, List<AnomalyItem> anomalies) {
        String text = String.format(
                "Total income: %s, total expenditure: %s, net savings: %s (savings rate: %s%%).",
                summary.totalIncome(),
                summary.totalExpenditure(),
                summary.netSavings(),
                summary.savingsRatePercent());

        List<String> recommendations = new ArrayList<>();
        summary.categoryBreakdown().stream()
                .filter(item -> item.type() == TransactionType.EXPENSE)
                .findFirst()
                .ifPresent(top -> recommendations.add(String.format(
                        "Review top expense category '%s' (%s, %s%% of expenses).",
                        top.categoryName(), top.totalAmount(), top.percentageOfTypeTotal())));
        if (recommendations.isEmpty()) {
            recommendations.add("Record expense transactions to receive category-level budget guidance.");
        }

        List<String> anomalyExplanations = anomalies.stream()
                .map(a -> String.format(
                        "Transaction #%d in '%s' on %s (%s) is %sx the monthly average (%s).",
                        a.transactionId(),
                        a.categoryName(),
                        a.date(),
                        a.amount(),
                        a.ratioToAverage(),
                        a.categoryMonthlyAverage()))
                .toList();

        return new AiInsightsPayload(text, recommendations, anomalyExplanations);
    }
}
