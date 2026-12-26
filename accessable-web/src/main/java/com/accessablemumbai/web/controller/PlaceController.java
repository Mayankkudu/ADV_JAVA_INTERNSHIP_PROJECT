package com.accessablemumbai.web.controller;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.dto.PlaceFacilityResponse;
import com.accessablemumbai.web.service.PlaceFacilityService;
import com.accessablemumbai.web.service.PlaceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/places")
public class PlaceController {
    private final PlaceService placeService;
    private final PlaceFacilityService placeFacilityService;

    public PlaceController(PlaceService placeService, PlaceFacilityService placeFacilityService) {
        this.placeService = placeService;
        this.placeFacilityService = placeFacilityService;
    }

    @GetMapping
    public List<Place> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category) {
        return placeService.search(query, category);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Place> getById(@PathVariable long id) {
        return ResponseEntity.of(placeService.findById(id));
    }

    @GetMapping("/{id}/facilities")
    public List<PlaceFacilityResponse> getFacilities(@PathVariable long id) {
        return placeFacilityService.findFacilitiesForPlace(id);
    }
}
