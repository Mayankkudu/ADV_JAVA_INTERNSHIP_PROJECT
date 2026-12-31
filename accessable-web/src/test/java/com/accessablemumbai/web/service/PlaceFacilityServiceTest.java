package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.PlaceFacilityResponse;
import com.accessablemumbai.web.persistence.entity.FacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityId;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityStatus;
import com.accessablemumbai.web.persistence.repository.PlaceFacilityRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaceFacilityServiceTest {

    @Mock
    private PlaceRepository placeRepository;

    @Mock
    private PlaceFacilityRepository placeFacilityRepository;

    private PlaceFacilityService service;

    @BeforeEach
    void setUp() {
        service = new PlaceFacilityService(placeRepository, placeFacilityRepository);
    }

    @Test
    void rejectsNonPositiveOrMissingPlaceId() {
        assertThrows(ResourceNotFoundException.class, () -> service.findFacilitiesForPlace(0L));
        verifyNoInteractions(placeRepository, placeFacilityRepository);

        when(placeRepository.existsById(99L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.findFacilitiesForPlace(99L));
        verifyNoInteractions(placeFacilityRepository);
    }

    @Test
    void returnsEmptyListWhenPlaceHasNoObservations() {
        when(placeRepository.existsById(10L)).thenReturn(true);
        when(placeFacilityRepository.findDetailedByPlaceId(10L)).thenReturn(List.of());

        List<PlaceFacilityResponse> result = service.findFacilitiesForPlace(10L);
        assertTrue(result.isEmpty());
    }

    @Test
    void preservesAllStatusesAndDefaultsNullStatusToUnknownNotNo() {
        PlaceEntity place = new PlaceEntity();
        place.setPlaceId(5L);

        FacilityEntity ramp = new FacilityEntity();
        ramp.setFacilityId(1L);
        ramp.setFacilityName("Wheelchair Ramp");
        ramp.setCategory("MOBILITY");
        ramp.setDescription("Entrance ramp");

        PlaceFacilityEntity pf = new PlaceFacilityEntity();
        pf.setId(new PlaceFacilityId(5L, 1L));
        pf.setPlace(place);
        pf.setFacility(ramp);
        pf.setStatus(null);
        pf.setMeasuredValue(new BigDecimal("110.00"));
        pf.setUnit("cm");
        pf.setObservedAt(Instant.parse("2026-12-26T10:00:00Z"));
        pf.setSourceSurveyId(12L);

        when(placeRepository.existsById(5L)).thenReturn(true);
        when(placeFacilityRepository.findDetailedByPlaceId(5L)).thenReturn(List.of(pf));

        List<PlaceFacilityResponse> responses = service.findFacilitiesForPlace(5L);
        assertEquals(1, responses.size());
        PlaceFacilityResponse dto = responses.get(0);
        assertEquals(5L, dto.placeId());
        assertEquals(1L, dto.facilityId());
        assertEquals("Wheelchair Ramp", dto.facilityName());
        assertEquals("MOBILITY", dto.category());
        assertEquals("UNKNOWN", dto.status());
        assertEquals(0, new BigDecimal("110.00").compareTo(dto.measuredValue()));
        assertEquals("cm", dto.unit());
        assertEquals(12L, dto.sourceSurveyId());

        for (PlaceFacilityStatus status : PlaceFacilityStatus.values()) {
            pf.setStatus(status);
            assertEquals(status.name(), service.findFacilitiesForPlace(5L).get(0).status());
        }
    }
}
