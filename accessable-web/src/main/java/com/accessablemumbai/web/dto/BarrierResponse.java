package com.accessablemumbai.web.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Public or admin view of a barrier report. */
public record BarrierResponse(
        Long barrierId,
        Long userId,
        Long placeId,
        Long edgeId,
        Long nodeId,
        String barrierType,
        String description,
        BigDecimal latitude,
        BigDecimal longitude,
        String status,
        Instant reportedAt) {
}
