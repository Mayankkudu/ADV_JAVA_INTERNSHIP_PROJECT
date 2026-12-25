package com.accessablemumbai.web.controller;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.security.SecurityConfig;
import com.accessablemumbai.web.service.PlaceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PlaceController.class)
@Import(SecurityConfig.class)
class PlaceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlaceService placeService;

    @Test
    void listPlacesForwardsFiltersAndReturnsJsonArray() throws Exception {
        when(placeService.search("clinic", "clinic")).thenReturn(List.of(
                new Place(2L, "Test Clinic", "clinic", 19.2048, 72.8736, "UNKNOWN")));

        mockMvc.perform(get("/api/places")
                        .param("query", "clinic")
                        .param("category", "clinic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].name").value("Test Clinic"))
                .andExpect(jsonPath("$[0].category").value("clinic"))
                .andExpect(jsonPath("$[0].accessibilityStatus").value("UNKNOWN"));

        verify(placeService).search("clinic", "clinic");
    }

    @Test
    void getPlaceByIdReturns200WhenFound() throws Exception {
        when(placeService.findById(10L)).thenReturn(Optional.of(
                new Place(10L, "Test Park", "park", 19.2071, 72.8752, "ACCESSIBLE")));

        mockMvc.perform(get("/api/places/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Test Park"))
                .andExpect(jsonPath("$.accessibilityStatus").value("ACCESSIBLE"));
    }

    @Test
    void getPlaceByIdReturns404WhenMissing() throws Exception {
        when(placeService.findById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/places/999"))
                .andExpect(status().isNotFound());
    }
}
