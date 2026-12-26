package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** JPA entity mapped to the {@code route_nodes} table. */
@Entity
@Table(name = "route_nodes")
public class RouteNodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "node_id")
    private Long nodeId;

    @Column(name = "osm_node_id", unique = true)
    private Long osmNodeId;

    @Column(name = "latitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "node_type", length = 80)
    private String nodeType;

    @Column(name = "has_audible_signal")
    private Boolean hasAudibleSignal;

    @Column(name = "has_traffic_signal")
    private Boolean hasTrafficSignal;

    @Column(name = "has_tactile_warning")
    private Boolean hasTactileWarning;

    @Column(name = "landmark_description", length = 500)
    private String landmarkDescription;

    public Long getNodeId() {
        return nodeId;
    }

    public void setNodeId(Long nodeId) {
        this.nodeId = nodeId;
    }

    public Long getOsmNodeId() {
        return osmNodeId;
    }

    public void setOsmNodeId(Long osmNodeId) {
        this.osmNodeId = osmNodeId;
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

    public String getNodeType() {
        return nodeType;
    }

    public void setNodeType(String nodeType) {
        this.nodeType = nodeType;
    }

    public Boolean getHasAudibleSignal() {
        return hasAudibleSignal;
    }

    public void setHasAudibleSignal(Boolean hasAudibleSignal) {
        this.hasAudibleSignal = hasAudibleSignal;
    }

    public Boolean getHasTrafficSignal() {
        return hasTrafficSignal;
    }

    public void setHasTrafficSignal(Boolean hasTrafficSignal) {
        this.hasTrafficSignal = hasTrafficSignal;
    }

    public Boolean getHasTactileWarning() {
        return hasTactileWarning;
    }

    public void setHasTactileWarning(Boolean hasTactileWarning) {
        this.hasTactileWarning = hasTactileWarning;
    }

    public String getLandmarkDescription() {
        return landmarkDescription;
    }

    public void setLandmarkDescription(String landmarkDescription) {
        this.landmarkDescription = landmarkDescription;
    }
}
