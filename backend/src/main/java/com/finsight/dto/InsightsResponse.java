package com.finsight.dto;

import com.finsight.entity.BudgetSource;
import java.util.List;

/**
 * Response payload containing deterministic anomalies and AI (or fallback) insights.
 */
public record InsightsResponse(
        BudgetSource source,
        String summary,
        List<String> recommendations,
        List<String> anomalyExplanations,
        List<AnomalyItem> anomalies) {
}
