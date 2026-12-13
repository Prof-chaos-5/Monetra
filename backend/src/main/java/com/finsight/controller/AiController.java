package com.finsight.controller;

import com.finsight.dto.InsightsRequest;
import com.finsight.dto.InsightsResponse;
import com.finsight.service.InsightsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoint for AI-assisted financial insights with deterministic fallback.
 */
@RestController
@RequestMapping("/api/ai")
@Tag(name = "AI Insights", description = "Guarded AI financial insights and anomaly explanations")
public class AiController {

    private final InsightsService insightsService;

    public AiController(InsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @PostMapping("/insights")
    @Operation(summary = "Generate financial insights (requires explicit consent)")
    public InsightsResponse insights(@RequestBody InsightsRequest request) {
        return insightsService.generateInsights(request);
    }
}
