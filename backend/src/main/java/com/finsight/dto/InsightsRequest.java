package com.finsight.dto;

import java.time.LocalDate;

/**
 * Request payload for generating financial insights (requires explicit user consent).
 */
public record InsightsRequest(
        boolean consent,
        LocalDate startDate,
        LocalDate endDate) {
}
