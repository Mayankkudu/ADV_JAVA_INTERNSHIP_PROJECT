package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaceServiceTest {

    @Mock
    private PlaceRepository placeRepository;

    private PlaceService placeService;

    @BeforeEach
    void setUp() {
        placeService = new PlaceService(placeRepository, new PlaceMapper());
    }

    @Test
    void searchNormalizesFiltersAndMapsEntitiesPreservingUnknown() {
        PlaceEntity garden = placeEntity(1L, "Test Park", "park", AccessibilityStatus.UNKNOWN);
        when(placeRepository.search("park", null)).thenReturn(List.of(garden));

        List<Place> results = placeService.search("  park ", "   ");

        assertEquals(1, results.size());
        assertEquals(1L, results.get(0).id());
        assertEquals("Test Park", results.get(0).name());
        assertEquals("UNKNOWN", results.get(0).accessibilityStatus());
        verify(placeRepository).search("park", null);
    }

    @Test
    void searchPassesNullWhenQueryAndCategoryAreBlank() {
        when(placeRepository.search(null, "clinic")).thenReturn(List.of());

        List<Place> results = placeService.search("", " clinic ");

        assertTrue(results.isEmpty());
        verify(placeRepository).search(null, "clinic");
    }

    @Test
    void findByIdReturnsMappedPlaceWhenFoundAndEmptyWhenMissingOrNonPositive() {
        PlaceEntity clinic = placeEntity(5L, "Test Clinic", "clinic", AccessibilityStatus.PARTIAL);
        when(placeRepository.findById(5L)).thenReturn(Optional.of(clinic));
        when(placeRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<Place> found = placeService.findById(5L);
        Optional<Place> missing = placeService.findById(999L);
        Optional<Place> nonPositive = placeService.findById(0L);

        assertTrue(found.isPresent());
        assertEquals("PARTIAL", found.get().accessibilityStatus());
        assertTrue(missing.isEmpty());
        assertTrue(nonPositive.isEmpty());
        verify(placeRepository).findById(5L);
        verify(placeRepository).findById(999L);
    }

    @Test
    void findByIdShortCircuitsNegativeIdsWithoutQueryingRepository() {
        assertTrue(placeService.findById(-1L).isEmpty());
        verifyNoInteractions(placeRepository);
    }

    private static PlaceEntity placeEntity(long id, String name, String category, AccessibilityStatus status) {
        PlaceEntity entity = new PlaceEntity();
        entity.setPlaceId(id);
        entity.setName(name);
        entity.setCategory(category);
        entity.setLatitude(new BigDecimal("19.2059442"));
        entity.setLongitude(new BigDecimal("72.8745916"));
        entity.setOverallAccessibilityStatus(status);
        return entity;
    }
}
