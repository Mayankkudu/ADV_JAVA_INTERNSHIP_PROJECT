package com.accessablemumbai.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Request payload for {@code POST /api/barriers}. Exactly one target ID must be supplied. */
public record BarrierSubmissionRequest(
        @NotBlank(message = "Barrier type is required")
        @Size(max = 100, message = "Barrier type must be at most 100 characters")
        String barrierType,

        @NotBlank(message = "Description is required")
        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @NotNull(message = "Latitude is required")
        @DecimalMin(value = "-90.0000000", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0000000", message = "Latitude must be <= 90")
        BigDecimal latitude,

        @NotNull(message = "Longitude is required")
        @DecimalMin(value = "-180.0000000", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0000000", message = "Longitude must be <= 180")
        BigDecimal longitude,

        Long placeId,
        Long edgeId,
        Long nodeId) {
}
