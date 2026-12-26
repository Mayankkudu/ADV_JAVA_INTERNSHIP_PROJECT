package com.accessablemumbai.core.model;

/** Public location returned by the place-search API. */
public record Place(
        long id,
        String name,
        String category,
        double latitude,
        double longitude,
        String accessibilityStatus) {
}
