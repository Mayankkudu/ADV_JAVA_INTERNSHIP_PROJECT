package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlaceMapperTest {

    private final PlaceMapper mapper = new PlaceMapper();

    @Test
    void mapsEntityFieldsAndPreservesUnknownStatus() {
        PlaceEntity entity = new PlaceEntity();
        entity.setPlaceId(42L);
        entity.setName("Thakur Village Garden");
        entity.setCategory("park");
        entity.setLatitude(new BigDecimal("19.2071000"));
        entity.setLongitude(new BigDecimal("72.8752000"));
        entity.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);

        Place dto = mapper.toDto(entity);

        assertEquals(42L, dto.id());
        assertEquals("Thakur Village Garden", dto.name());
        assertEquals("park", dto.category());
        assertEquals(19.2071000, dto.latitude());
        assertEquals(72.8752000, dto.longitude());
        assertEquals("UNKNOWN", dto.accessibilityStatus());
    }

    @Test
    void defaultsNullStatusToUnknownInsteadOfUnavailable() {
        PlaceEntity entity = new PlaceEntity();
        entity.setPlaceId(7L);
        entity.setName("Kandivali East Clinic");
        entity.setCategory("clinic");
        entity.setLatitude(new BigDecimal("19.2048000"));
        entity.setLongitude(new BigDecimal("72.8736000"));
        entity.setOverallAccessibilityStatus(null);

        Place dto = mapper.toDto(entity);

        assertEquals("UNKNOWN", dto.accessibilityStatus());
    }

    @Test
    void rejectsNullEntityOrMissingId() {
        assertThrows(NullPointerException.class, () -> mapper.toDto(null));

        PlaceEntity withoutId = new PlaceEntity();
        withoutId.setName("Missing Id");
        withoutId.setCategory("park");
        withoutId.setLatitude(new BigDecimal("19.2050000"));
        withoutId.setLongitude(new BigDecimal("72.8740000"));
        assertThrows(NullPointerException.class, () -> mapper.toDto(withoutId));
    }
}
