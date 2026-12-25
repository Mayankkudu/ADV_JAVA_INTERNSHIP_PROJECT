package com.accessablemumbai.core.model;

import java.util.List;

/** Calculated pedestrian route outcome, including text directions, warnings, and verification status. */
public record RouteResult(
        boolean routeFound,
        double totalDistanceMeters,
        List<Long> nodeIds,
        List<Long> edgeIds,
        List<Coordinate> coordinates,
        List<String> directions,
        List<String> warnings,
        String verificationStatus,
        String message) {
}
