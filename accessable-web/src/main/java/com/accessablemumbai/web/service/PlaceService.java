package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.Place;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class PlaceService {
    private final List<Place> places = List.of(
            new Place(1, "Thakur Village Garden", "park", 19.2071000, 72.8752000, "UNKNOWN"),
            new Place(2, "Kandivali East Clinic", "clinic", 19.2048000, 72.8736000, "UNKNOWN"),
            new Place(3, "Thakur Village Bus Stop", "bus_stop", 19.2064000, 72.8761000, "UNKNOWN"));

    public List<Place> search(String query, String category) {
        return places.stream()
                .filter(place -> query == null || query.isBlank()
                        || place.name().toLowerCase().contains(query.toLowerCase()))
                .filter(place -> category == null || category.isBlank()
                        || place.category().equalsIgnoreCase(category))
                .toList();
    }

    public Optional<Place> findById(long id) {
        return places.stream().filter(place -> place.id() == id).findFirst();
    }
}
