package com.accessablemumbai.web.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Read-only DTO representing an observed accessibility facility for a place. */
public record PlaceFacilityResponse(
        Long placeId,
        Long facilityId,
        String facilityName,
        String category,
        String description,
        String status,
        BigDecimal measuredValue,
        String unit,
        Instant observedAt,
        Long sourceSurveyId) {
}
