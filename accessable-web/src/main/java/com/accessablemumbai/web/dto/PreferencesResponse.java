package com.accessablemumbai.web.dto;

import java.math.BigDecimal;

/** Response payload representing the authenticated user's accessibility and UI preferences. */
public record PreferencesResponse(
        Long userId,
        boolean stepFree,
        boolean avoidUnknown,
        BigDecimal minWidthCm,
        BigDecimal maxSlopePercent,
        boolean voiceAssistance,
        boolean tactileGuidance,
        boolean audibleGuidance,
        boolean highContrast,
        boolean largeText,
        boolean visualGuidance,
        boolean vibrationGuidance) {
}
