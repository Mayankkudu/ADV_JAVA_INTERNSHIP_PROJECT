package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.PlaceFacilityResponse;
import com.accessablemumbai.web.persistence.entity.FacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityStatus;
import com.accessablemumbai.web.persistence.repository.PlaceFacilityRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-only service for retrieving accessibility facility observations associated with a place. */
@Service
public class PlaceFacilityService {

    private final PlaceRepository placeRepository;
    private final PlaceFacilityRepository placeFacilityRepository;

    public PlaceFacilityService(
            PlaceRepository placeRepository,
            PlaceFacilityRepository placeFacilityRepository) {
        this.placeRepository = placeRepository;
        this.placeFacilityRepository = placeFacilityRepository;
    }

    @Transactional(readOnly = true)
    public List<PlaceFacilityResponse> findFacilitiesForPlace(long placeId) {
        if (placeId <= 0 || !placeRepository.existsById(placeId)) {
            throw new ResourceNotFoundException("Place not found");
        }
        return placeFacilityRepository.findDetailedByPlaceId(placeId).stream()
                .map(PlaceFacilityService::toResponse)
                .toList();
    }

    private static PlaceFacilityResponse toResponse(PlaceFacilityEntity entity) {
        FacilityEntity facility = entity.getFacility();
        PlaceFacilityStatus status = entity.getStatus() == null
                ? PlaceFacilityStatus.UNKNOWN
                : entity.getStatus();
        return new PlaceFacilityResponse(
                entity.getId().getPlaceId(),
                facility.getFacilityId(),
                facility.getFacilityName(),
                facility.getCategory(),
                facility.getDescription(),
                status.name(),
                entity.getMeasuredValue(),
                entity.getUnit(),
                entity.getObservedAt(),
                entity.getSourceSurveyId());
    }
}
