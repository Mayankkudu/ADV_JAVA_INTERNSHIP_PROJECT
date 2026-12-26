package com.accessablemumbai.web.persistence.entity;

/**
 * Five-state accessibility classification stored in {@code places.overall_accessibility_status}
 * and {@code route_edges.accessibility_status}.
 * {@code UNKNOWN} is explicit and must never be treated as {@code UNAVAILABLE} or {@code INACCESSIBLE}.
 */
public enum AccessibilityStatus {
    ACCESSIBLE,
    PARTIAL,
    INACCESSIBLE,
    UNKNOWN,
    UNAVAILABLE
}
