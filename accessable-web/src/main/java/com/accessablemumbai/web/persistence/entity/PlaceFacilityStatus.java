package com.accessablemumbai.web.persistence.entity;

/**
 * Five-state facility observation status stored in {@code place_facilities.status}.
 * Each value is preserved distinctly; {@code UNKNOWN} is never coerced to {@code NO} or {@code UNAVAILABLE}.
 */
public enum PlaceFacilityStatus {
    YES,
    NO,
    UNKNOWN,
    PARTIAL,
    UNAVAILABLE
}
