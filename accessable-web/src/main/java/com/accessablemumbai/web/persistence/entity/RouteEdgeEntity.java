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

/** JPA entity mapped to the {@code route_edges} table. */
@Entity
@Table(name = "route_edges")
public class RouteEdgeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "edge_id")
    private Long edgeId;

    @Column(name = "from_node", nullable = false)
    private Long fromNode;

    @Column(name = "to_node", nullable = false)
    private Long toNode;

    @Column(name = "distance_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal distanceM;

    @Column(name = "width_cm", precision = 7, scale = 2)
    private BigDecimal widthCm;

    @Column(name = "slope_percent", precision = 6, scale = 2)
    private BigDecimal slopePercent;

    @Column(name = "has_stairs")
    private Boolean hasStairs;

    @Column(name = "has_tactile_paving")
    private Boolean hasTactilePaving;

    @Column(name = "has_overhead_obstacle")
    private Boolean hasOverheadObstacle;

    @Column(name = "has_open_drain")
    private Boolean hasOpenDrain;

    @Column(name = "has_open_manhole")
    private Boolean hasOpenManhole;

    @Column(name = "surface_condition", length = 100)
    private String surfaceCondition;

    @Column(name = "is_blocked")
    private Boolean blocked;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "accessibility_status",
            nullable = false,
            columnDefinition = "ENUM('ACCESSIBLE', 'PARTIAL', 'INACCESSIBLE', 'UNKNOWN', 'UNAVAILABLE')")
    private AccessibilityStatus accessibilityStatus = AccessibilityStatus.UNKNOWN;

    @Column(name = "source_survey_id")
    private Long sourceSurveyId;

    @Column(name = "observed_at")
    private Instant observedAt;

    public Long getEdgeId() {
        return edgeId;
    }

    public void setEdgeId(Long edgeId) {
        this.edgeId = edgeId;
    }

    public Long getFromNode() {
        return fromNode;
    }

    public void setFromNode(Long fromNode) {
        this.fromNode = fromNode;
    }

    public Long getToNode() {
        return toNode;
    }

    public void setToNode(Long toNode) {
        this.toNode = toNode;
    }

    public BigDecimal getDistanceM() {
        return distanceM;
    }

    public void setDistanceM(BigDecimal distanceM) {
        this.distanceM = distanceM;
    }

    public BigDecimal getWidthCm() {
        return widthCm;
    }

    public void setWidthCm(BigDecimal widthCm) {
        this.widthCm = widthCm;
    }

    public BigDecimal getSlopePercent() {
        return slopePercent;
    }

    public void setSlopePercent(BigDecimal slopePercent) {
        this.slopePercent = slopePercent;
    }

    public Boolean getHasStairs() {
        return hasStairs;
    }

    public void setHasStairs(Boolean hasStairs) {
        this.hasStairs = hasStairs;
    }

    public Boolean getHasTactilePaving() {
        return hasTactilePaving;
    }

    public void setHasTactilePaving(Boolean hasTactilePaving) {
        this.hasTactilePaving = hasTactilePaving;
    }

    public Boolean getHasOverheadObstacle() {
        return hasOverheadObstacle;
    }

    public void setHasOverheadObstacle(Boolean hasOverheadObstacle) {
        this.hasOverheadObstacle = hasOverheadObstacle;
    }

    public Boolean getHasOpenDrain() {
        return hasOpenDrain;
    }

    public void setHasOpenDrain(Boolean hasOpenDrain) {
        this.hasOpenDrain = hasOpenDrain;
    }

    public Boolean getHasOpenManhole() {
        return hasOpenManhole;
    }

    public void setHasOpenManhole(Boolean hasOpenManhole) {
        this.hasOpenManhole = hasOpenManhole;
    }

    public String getSurfaceCondition() {
        return surfaceCondition;
    }

    public void setSurfaceCondition(String surfaceCondition) {
        this.surfaceCondition = surfaceCondition;
    }

    public Boolean getBlocked() {
        return blocked;
    }

    public void setBlocked(Boolean blocked) {
        this.blocked = blocked;
    }

    public AccessibilityStatus getAccessibilityStatus() {
        return accessibilityStatus;
    }

    public void setAccessibilityStatus(AccessibilityStatus accessibilityStatus) {
        this.accessibilityStatus = accessibilityStatus == null
                ? AccessibilityStatus.UNKNOWN
                : accessibilityStatus;
    }

    public Long getSourceSurveyId() {
        return sourceSurveyId;
    }

    public void setSourceSurveyId(Long sourceSurveyId) {
        this.sourceSurveyId = sourceSurveyId;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public void setObservedAt(Instant observedAt) {
        this.observedAt = observedAt;
    }
}
