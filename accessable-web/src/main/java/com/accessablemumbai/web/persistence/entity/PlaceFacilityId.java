package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/** Composite primary key for {@code place_facilities(place_id, facility_id)}. */
@Embeddable
public class PlaceFacilityId implements Serializable {

    @Column(name = "place_id", nullable = false)
    private Long placeId;

    @Column(name = "facility_id", nullable = false)
    private Long facilityId;

    public PlaceFacilityId() {
    }

    public PlaceFacilityId(Long placeId, Long facilityId) {
        this.placeId = placeId;
        this.facilityId = facilityId;
    }

    public Long getPlaceId() {
        return placeId;
    }

    public void setPlaceId(Long placeId) {
        this.placeId = placeId;
    }

    public Long getFacilityId() {
        return facilityId;
    }

    public void setFacilityId(Long facilityId) {
        this.facilityId = facilityId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PlaceFacilityId that)) {
            return false;
        }
        return Objects.equals(placeId, that.placeId) && Objects.equals(facilityId, that.facilityId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(placeId, facilityId);
    }
}
