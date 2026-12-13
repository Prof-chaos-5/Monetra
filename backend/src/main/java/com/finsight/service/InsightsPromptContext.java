package com.finsight.service;

import com.finsight.dto.AnalyticsSummaryResponse;
import com.finsight.dto.AnomalyItem;
import java.util.List;

/**
 * Aggregated, PII-free input context for AI financial insights.
 */
public record InsightsPromptContext(
        AnalyticsSummaryResponse summary,
        List<AnomalyItem> anomalies) {
}
