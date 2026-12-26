package com.accessablemumbai.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/**
 * Request payload for {@code POST /api/routes/calculate}.
 * Start and end may be specified by node ID, place ID, or latitude/longitude coordinates.
 */
public record RouteCalculationRequest(
        Long startNodeId,
        Long endNodeId,
        Long startPlaceId,
        Long endPlaceId,

        @DecimalMin(value = "-90.0000000", message = "startLatitude must be >= -90")
        @DecimalMax(value = "90.0000000", message = "startLatitude must be <= 90")
        BigDecimal startLatitude,

        @DecimalMin(value = "-180.0000000", message = "startLongitude must be >= -180")
        @DecimalMax(value = "180.0000000", message = "startLongitude must be <= 180")
        BigDecimal startLongitude,

        @DecimalMin(value = "-90.0000000", message = "endLatitude must be >= -90")
        @DecimalMax(value = "90.0000000", message = "endLatitude must be <= 90")
        BigDecimal endLatitude,

        @DecimalMin(value = "-180.0000000", message = "endLongitude must be >= -180")
        @DecimalMax(value = "180.0000000", message = "endLongitude must be <= 180")
        BigDecimal endLongitude,

        Boolean stepFree,
        Boolean avoidUnknown,

        @DecimalMin(value = "0.00", message = "minWidthCm must be non-negative")
        BigDecimal minWidthCm,

        @DecimalMin(value = "0.00", message = "maxSlopePercent must be non-negative")
        @DecimalMax(value = "100.00", message = "maxSlopePercent must be <= 100")
        BigDecimal maxSlopePercent,

        Boolean tactileGuidance,
        Boolean audibleGuidance) {
}
