package com.accessable.core;

/** Exactly one target is required for a survey submission. */
public record SurveyTarget(Long placeId, Long edgeId, Long nodeId) {
    public SurveyTarget { if ((placeId == null ? 0 : 1) + (edgeId == null ? 0 : 1) + (nodeId == null ? 0 : 1) != 1) throw new IllegalArgumentException("Exactly one survey target is required"); }
}
