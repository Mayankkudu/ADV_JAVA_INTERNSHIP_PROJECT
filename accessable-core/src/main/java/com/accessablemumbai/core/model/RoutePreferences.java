package com.accessablemumbai.core.model;

/** Accessibility constraints applied when filtering edges during route calculation. */
public record RoutePreferences(
        boolean stepFree,
        boolean avoidUnknown,
        Double minWidthCm,
        Double maxSlopePercent,
        boolean tactileGuidance,
        boolean audibleGuidance) {

    public RoutePreferences {
        if (minWidthCm != null && minWidthCm < 0) {
            throw new IllegalArgumentException("minWidthCm must be non-negative");
        }
        if (maxSlopePercent != null && (maxSlopePercent < 0 || maxSlopePercent > 100)) {
            throw new IllegalArgumentException("maxSlopePercent must be between 0 and 100");
        }
    }

    public static RoutePreferences defaults() {
        return new RoutePreferences(true, false, null, null, false, false);
    }
}
