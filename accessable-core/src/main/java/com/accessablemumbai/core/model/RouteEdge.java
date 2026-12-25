package com.accessablemumbai.core.model;

import java.util.Objects;

/** Directed or bidirectional pedestrian segment connecting two {@link RouteNode}s. */
public record RouteEdge(
        long edgeId,
        long fromNodeId,
        long toNodeId,
        boolean bidirectional,
        double distanceMeters,
        Double widthCm,
        Double slopePercent,
        Boolean hasStairs,
        Boolean hasTactilePaving,
        Boolean hasOverheadObstacle,
        Boolean hasOpenDrain,
        Boolean hasOpenManhole,
        String surfaceCondition,
        boolean blocked,
        String accessibilityStatus,
        Long sourceSurveyId) {

    public RouteEdge {
        if (fromNodeId == toNodeId) {
            throw new IllegalArgumentException("Route edge cannot be a self-loop");
        }
        if (distanceMeters <= 0) {
            throw new IllegalArgumentException("Route edge distanceMeters must be positive");
        }
        if (widthCm != null && widthCm < 0) {
            throw new IllegalArgumentException("Route edge widthCm must be non-negative");
        }
        if (slopePercent != null && (slopePercent < 0 || slopePercent > 100)) {
            throw new IllegalArgumentException("Route edge slopePercent must be between 0 and 100");
        }
        accessibilityStatus = Objects.requireNonNullElse(accessibilityStatus, "UNKNOWN");
    }
}
