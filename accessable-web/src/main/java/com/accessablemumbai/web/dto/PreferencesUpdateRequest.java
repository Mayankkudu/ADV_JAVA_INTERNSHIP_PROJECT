package com.accessablemumbai.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/** Request payload for {@code PUT /api/preferences}. */
public record PreferencesUpdateRequest(
        Boolean stepFree,
        Boolean avoidUnknown,

        @DecimalMin(value = "0.00", message = "minWidthCm must be non-negative")
        @DecimalMax(value = "9999.99", message = "minWidthCm must be at most 9999.99")
        BigDecimal minWidthCm,

        @DecimalMin(value = "0.00", message = "maxSlopePercent must be non-negative")
        @DecimalMax(value = "100.00", message = "maxSlopePercent must be at most 100.00")
        BigDecimal maxSlopePercent,

        Boolean voiceAssistance,
        Boolean tactileGuidance,
        Boolean audibleGuidance,
        Boolean highContrast,
        Boolean largeText,
        Boolean visualGuidance,
        Boolean vibrationGuidance) {
}
