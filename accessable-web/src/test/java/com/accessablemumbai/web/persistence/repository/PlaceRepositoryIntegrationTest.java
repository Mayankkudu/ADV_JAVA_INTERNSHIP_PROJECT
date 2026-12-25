package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.OsmType;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.service.PlaceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class PlaceRepositoryIntegrationTest {

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private PlaceService placeService;

    @Test
    void searchFiltersByQueryAndCategoryAndPreservesUnknown() {
        PlaceEntity park = new PlaceEntity();
        park.setOsmId(-900001L);
        park.setOsmType(OsmType.WAY);
        park.setName("Synthetic QA Garden");
        park.setCategory("park");
        park.setLatitude(new BigDecimal("19.2071000"));
        park.setLongitude(new BigDecimal("72.8752000"));
        park.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);

        PlaceEntity clinic = new PlaceEntity();
        clinic.setOsmId(-900002L);
        clinic.setOsmType(OsmType.NODE);
        clinic.setName("Synthetic QA Clinic");
        clinic.setCategory("clinic");
        clinic.setLatitude(new BigDecimal("19.2048000"));
        clinic.setLongitude(new BigDecimal("72.8736000"));
        clinic.setOverallAccessibilityStatus(AccessibilityStatus.PARTIAL);

        placeRepository.saveAndFlush(park);
        placeRepository.saveAndFlush(clinic);

        List<Place> byQuery = placeService.search("garden", null);
        assertTrue(byQuery.stream().anyMatch(p -> p.name().equals("Synthetic QA Garden")
                && "UNKNOWN".equals(p.accessibilityStatus())));
        assertTrue(byQuery.stream().noneMatch(p -> p.name().equals("Synthetic QA Clinic")));

        List<Place> byCategory = placeService.search(null, "CLINIC");
        assertTrue(byCategory.stream().anyMatch(p -> p.name().equals("Synthetic QA Clinic")
                && "PARTIAL".equals(p.accessibilityStatus())));
        assertTrue(byCategory.stream().noneMatch(p -> p.name().equals("Synthetic QA Garden")));

        Optional<Place> fetched = placeService.findById(park.getPlaceId());
        assertTrue(fetched.isPresent());
        assertEquals("UNKNOWN", fetched.get().accessibilityStatus());

        assertTrue(placeService.findById(Long.MAX_VALUE).isEmpty());
    }
}
