package com.accessablemumbai.core.model;

/** Navigable vertex in the pedestrian accessibility routing graph. */
public record RouteNode(
        long nodeId,
        double latitude,
        double longitude,
        String nodeType,
        Boolean hasAudibleSignal,
        Boolean hasTrafficSignal,
        Boolean hasTactileWarning,
        String landmarkDescription) {
}
