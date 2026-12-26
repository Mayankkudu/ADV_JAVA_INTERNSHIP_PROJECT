package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.Place;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class PlaceService {

    private final PlaceRepository placeRepository;
    private final PlaceMapper placeMapper;

    public PlaceService(PlaceRepository placeRepository, PlaceMapper placeMapper) {
        this.placeRepository = placeRepository;
        this.placeMapper = placeMapper;
    }

    @Transactional(readOnly = true)
    public List<Place> search(String query, String category) {
        String normalizedQuery = normalizeFilter(query);
        String normalizedCategory = normalizeFilter(category);
        return placeRepository.search(normalizedQuery, normalizedCategory).stream()
                .map(placeMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<Place> findById(long id) {
        if (id <= 0) {
            return Optional.empty();
        }
        return placeRepository.findById(id).map(placeMapper::toDto);
    }

    private static String normalizeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }
}
