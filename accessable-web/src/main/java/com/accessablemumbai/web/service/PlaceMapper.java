package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import org.springframework.stereotype.Component;

import java.util.Objects;

/** Explicit mapper between {@link PlaceEntity} and the core {@link Place} DTO record. */
@Component
public class PlaceMapper {

    public Place toDto(PlaceEntity entity) {
        Objects.requireNonNull(entity, "place entity must not be null");
        Long id = Objects.requireNonNull(entity.getPlaceId(), "place entity id must not be null");
        double latitude = Objects.requireNonNull(entity.getLatitude(), "latitude must not be null").doubleValue();
        double longitude = Objects.requireNonNull(entity.getLongitude(), "longitude must not be null").doubleValue();
        AccessibilityStatus status = entity.getOverallAccessibilityStatus() == null
                ? AccessibilityStatus.UNKNOWN
                : entity.getOverallAccessibilityStatus();

        return new Place(
                id,
                entity.getName(),
                entity.getCategory(),
                latitude,
                longitude,
                status.name());
    }
}
