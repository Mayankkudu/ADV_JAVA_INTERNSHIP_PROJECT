package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.FacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityId;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityStatus;
import com.accessablemumbai.web.persistence.repository.FacilityRepository;
import com.accessablemumbai.web.persistence.repository.PlaceFacilityRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlaceFacilityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private PlaceFacilityRepository placeFacilityRepository;

    @Test
    void preservesAllFiveStatusesOrderingFieldsAndCatalogSeparation() throws Exception {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(-940001L);
        place.setName("Synthetic Facility Place");
        place.setCategory("clinic");
        place.setLatitude(new BigDecimal("19.2059442"));
        place.setLongitude(new BigDecimal("72.8745916"));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity savedPlace = placeRepository.saveAndFlush(place);

        // Catalog facility NOT linked to this place must NEVER appear or be inferred as NO.
        FacilityEntity unlinkedCatalog = new FacilityEntity();
        unlinkedCatalog.setFacilityName("QA_UNLINKED_CATALOG_ONLY");
        unlinkedCatalog.setCategory("GENERAL");
        unlinkedCatalog.setDescription("Catalog row without place observation");
        facilityRepository.saveAndFlush(unlinkedCatalog);

        // Place with zero recorded facilities returns 200 [] (unlinked catalog rows excluded).
        mockMvc.perform(get("/api/places/{id}/facilities", savedPlace.getPlaceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Missing place returns 404.
        mockMvc.perform(get("/api/places/99999999/facilities"))
                .andExpect(status().isNotFound());

        // Link 5 observations across categories to verify ordering (category ASC, facilityName ASC) & all statuses.
        saveObservation(savedPlace, "Zebra Tactile Strip", "VISION", PlaceFacilityStatus.UNKNOWN, null, null);
        saveObservation(savedPlace, "Audible Signal", "VISION", PlaceFacilityStatus.UNAVAILABLE, null, null);
        saveObservation(savedPlace, "Ramp Entry", "MOBILITY", PlaceFacilityStatus.YES, new BigDecimal("7.50"), "percent_slope");
        saveObservation(savedPlace, "Doorway Width", "MOBILITY", PlaceFacilityStatus.PARTIAL, new BigDecimal("85.00"), "cm");
        saveObservation(savedPlace, "Accessible Restroom", "MOBILITY", PlaceFacilityStatus.NO, null, null);

        mockMvc.perform(get("/api/places/{id}/facilities", savedPlace.getPlaceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                // Ordered by category ASC (MOBILITY before VISION), then facilityName ASC.
                .andExpect(jsonPath("$[0].facilityName").value("Accessible Restroom"))
                .andExpect(jsonPath("$[0].status").value("NO"))
                .andExpect(jsonPath("$[1].facilityName").value("Doorway Width"))
                .andExpect(jsonPath("$[1].status").value("PARTIAL"))
                .andExpect(jsonPath("$[1].measuredValue").value(85.0))
                .andExpect(jsonPath("$[1].unit").value("cm"))
                .andExpect(jsonPath("$[2].facilityName").value("Ramp Entry"))
                .andExpect(jsonPath("$[2].status").value("YES"))
                .andExpect(jsonPath("$[3].facilityName").value("Audible Signal"))
                .andExpect(jsonPath("$[3].status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$[4].facilityName").value("Zebra Tactile Strip"))
                .andExpect(jsonPath("$[4].status").value("UNKNOWN"))
                .andExpect(jsonPath("$[*].facilityName", not(hasItem("QA_UNLINKED_CATALOG_ONLY"))));
    }

    private void saveObservation(
            PlaceEntity place,
            String name,
            String category,
            PlaceFacilityStatus status,
            BigDecimal measuredValue,
            String unit) {
        FacilityEntity savedFacility = facilityRepository.findAll().stream()
                .filter(existing -> name.equals(existing.getFacilityName()))
                .findFirst()
                .orElseGet(() -> {
                    FacilityEntity facility = new FacilityEntity();
                    facility.setFacilityName(name);
                    facility.setCategory(category);
                    facility.setDescription("Synthetic test facility");
                    return facilityRepository.saveAndFlush(facility);
                });

        PlaceFacilityEntity pf = new PlaceFacilityEntity();
        pf.setId(new PlaceFacilityId(place.getPlaceId(), savedFacility.getFacilityId()));
        pf.setPlace(place);
        pf.setFacility(savedFacility);
        pf.setStatus(status);
        pf.setMeasuredValue(measuredValue);
        pf.setUnit(unit);
        pf.setObservedAt(Instant.parse("2026-12-26T10:00:00Z"));
        placeFacilityRepository.saveAndFlush(pf);
    }
}
