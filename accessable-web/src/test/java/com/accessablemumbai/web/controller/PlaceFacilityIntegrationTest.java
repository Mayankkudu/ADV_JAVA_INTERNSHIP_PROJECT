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
    void preservesAllFiveFacilityStatusesAndReturnsEmptyListWhenUnrecorded() throws Exception {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(-940001L);
        place.setName("Synthetic Facility Place");
        place.setCategory("clinic");
        place.setLatitude(new BigDecimal("19.2059442"));
        place.setLongitude(new BigDecimal("72.8745916"));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity savedPlace = placeRepository.saveAndFlush(place);

        // Place with zero recorded facilities returns 200 [].
        mockMvc.perform(get("/api/places/{id}/facilities", savedPlace.getPlaceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Missing place returns 404.
        mockMvc.perform(get("/api/places/99999999/facilities"))
                .andExpect(status().isNotFound());

        PlaceFacilityStatus[] allStatuses = PlaceFacilityStatus.values();
        for (int i = 0; i < allStatuses.length; i++) {
            FacilityEntity facility = new FacilityEntity();
            facility.setFacilityName("QA_FACILITY_" + allStatuses[i].name() + "_" + i);
            facility.setCategory("MOBILITY");
            facility.setDescription("Synthetic test facility");
            FacilityEntity savedFacility = facilityRepository.saveAndFlush(facility);

            PlaceFacilityEntity pf = new PlaceFacilityEntity();
            pf.setId(new PlaceFacilityId(savedPlace.getPlaceId(), savedFacility.getFacilityId()));
            pf.setPlace(savedPlace);
            pf.setFacility(savedFacility);
            pf.setStatus(allStatuses[i]);
            placeFacilityRepository.saveAndFlush(pf);
        }

        mockMvc.perform(get("/api/places/{id}/facilities", savedPlace.getPlaceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[?(@.status=='YES')].status").exists())
                .andExpect(jsonPath("$[?(@.status=='NO')].status").exists())
                .andExpect(jsonPath("$[?(@.status=='UNKNOWN')].status").exists())
                .andExpect(jsonPath("$[?(@.status=='PARTIAL')].status").exists())
                .andExpect(jsonPath("$[?(@.status=='UNAVAILABLE')].status").exists());
    }
}
