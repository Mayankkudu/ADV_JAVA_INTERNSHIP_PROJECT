package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** JPA entity mapped to the {@code places} table in {@code database/schema.sql}. */
@Entity
@Table(name = "places")
public class PlaceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "place_id")
    private Long placeId;

    @Column(name = "osm_id", unique = true)
    private Long osmId;

    @Enumerated(EnumType.STRING)
    @Column(name = "osm_type", columnDefinition = "ENUM('NODE', 'WAY', 'RELATION')")
    private OsmType osmType;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "category", nullable = false, length = 80)
    private String category;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "latitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "source", nullable = false, length = 80)
    private String source = "OpenStreetMap";

    @Enumerated(EnumType.STRING)
    @Column(
            name = "overall_accessibility_status",
            nullable = false,
            columnDefinition = "ENUM('ACCESSIBLE', 'PARTIAL', 'INACCESSIBLE', 'UNKNOWN', 'UNAVAILABLE')")
    private AccessibilityStatus overallAccessibilityStatus = AccessibilityStatus.UNKNOWN;

    @Column(name = "entrance_node_id")
    private Long entranceNodeId;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    public Long getPlaceId() {
        return placeId;
    }

    public void setPlaceId(Long placeId) {
        this.placeId = placeId;
    }

    public Long getOsmId() {
        return osmId;
    }

    public void setOsmId(Long osmId) {
        this.osmId = osmId;
    }

    public OsmType getOsmType() {
        return osmType;
    }

    public void setOsmType(OsmType osmType) {
        this.osmType = osmType;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude) {
        this.latitude = latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude) {
        this.longitude = longitude;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public AccessibilityStatus getOverallAccessibilityStatus() {
        return overallAccessibilityStatus;
    }

    public void setOverallAccessibilityStatus(AccessibilityStatus overallAccessibilityStatus) {
        this.overallAccessibilityStatus = overallAccessibilityStatus == null
                ? AccessibilityStatus.UNKNOWN
                : overallAccessibilityStatus;
    }

    public Long getEntranceNodeId() {
        return entranceNodeId;
    }

    public void setEntranceNodeId(Long entranceNodeId) {
        this.entranceNodeId = entranceNodeId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
