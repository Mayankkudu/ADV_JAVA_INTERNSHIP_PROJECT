package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** JPA entity mapped to the {@code place_facilities} junction table. */
@Entity
@Table(name = "place_facilities")
public class PlaceFacilityEntity {

    @EmbeddedId
    private PlaceFacilityId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("placeId")
    @JoinColumn(name = "place_id", nullable = false)
    private PlaceEntity place;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("facilityId")
    @JoinColumn(name = "facility_id", nullable = false)
    private FacilityEntity facility;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            columnDefinition = "ENUM('YES', 'NO', 'UNKNOWN', 'PARTIAL', 'UNAVAILABLE')")
    private PlaceFacilityStatus status = PlaceFacilityStatus.UNKNOWN;

    @Column(name = "measured_value", precision = 10, scale = 2)
    private BigDecimal measuredValue;

    @Column(name = "unit", length = 30)
    private String unit;

    @Column(name = "observed_at")
    private Instant observedAt;

    @Column(name = "source_survey_id")
    private Long sourceSurveyId;

    public PlaceFacilityId getId() {
        return id;
    }

    public void setId(PlaceFacilityId id) {
        this.id = id;
    }

    public PlaceEntity getPlace() {
        return place;
    }

    public void setPlace(PlaceEntity place) {
        this.place = place;
    }

    public FacilityEntity getFacility() {
        return facility;
    }

    public void setFacility(FacilityEntity facility) {
        this.facility = facility;
    }

    public PlaceFacilityStatus getStatus() {
        return status;
    }

    public void setStatus(PlaceFacilityStatus status) {
        this.status = status == null ? PlaceFacilityStatus.UNKNOWN : status;
    }

    public BigDecimal getMeasuredValue() {
        return measuredValue;
    }

    public void setMeasuredValue(BigDecimal measuredValue) {
        this.measuredValue = measuredValue;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public void setObservedAt(Instant observedAt) {
        this.observedAt = observedAt;
    }

    public Long getSourceSurveyId() {
        return sourceSurveyId;
    }

    public void setSourceSurveyId(Long sourceSurveyId) {
        this.sourceSurveyId = sourceSurveyId;
    }
}
