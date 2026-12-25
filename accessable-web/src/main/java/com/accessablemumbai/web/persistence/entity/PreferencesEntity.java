package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** JPA entity mapped to the {@code preferences} table (1:1 shared PK with {@code users}). */
@Entity
@Table(name = "preferences")
public class PreferencesEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "step_free", nullable = false)
    private boolean stepFree = true;

    @Column(name = "avoid_unknown", nullable = false)
    private boolean avoidUnknown;

    @Column(name = "min_width_cm", precision = 6, scale = 2)
    private BigDecimal minWidthCm;

    @Column(name = "max_slope_percent", precision = 5, scale = 2)
    private BigDecimal maxSlopePercent;

    @Column(name = "voice_assistance", nullable = false)
    private boolean voiceAssistance;

    @Column(name = "tactile_guidance", nullable = false)
    private boolean tactileGuidance;

    @Column(name = "audible_guidance", nullable = false)
    private boolean audibleGuidance;

    @Column(name = "high_contrast", nullable = false)
    private boolean highContrast;

    @Column(name = "large_text", nullable = false)
    private boolean largeText;

    @Column(name = "visual_guidance", nullable = false)
    private boolean visualGuidance;

    @Column(name = "vibration_guidance", nullable = false)
    private boolean vibrationGuidance;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public UserEntity getUser() {
        return user;
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }

    public boolean isStepFree() {
        return stepFree;
    }

    public void setStepFree(boolean stepFree) {
        this.stepFree = stepFree;
    }

    public boolean isAvoidUnknown() {
        return avoidUnknown;
    }

    public void setAvoidUnknown(boolean avoidUnknown) {
        this.avoidUnknown = avoidUnknown;
    }

    public BigDecimal getMinWidthCm() {
        return minWidthCm;
    }

    public void setMinWidthCm(BigDecimal minWidthCm) {
        this.minWidthCm = minWidthCm;
    }

    public BigDecimal getMaxSlopePercent() {
        return maxSlopePercent;
    }

    public void setMaxSlopePercent(BigDecimal maxSlopePercent) {
        this.maxSlopePercent = maxSlopePercent;
    }

    public boolean isVoiceAssistance() {
        return voiceAssistance;
    }

    public void setVoiceAssistance(boolean voiceAssistance) {
        this.voiceAssistance = voiceAssistance;
    }

    public boolean isTactileGuidance() {
        return tactileGuidance;
    }

    public void setTactileGuidance(boolean tactileGuidance) {
        this.tactileGuidance = tactileGuidance;
    }

    public boolean isAudibleGuidance() {
        return audibleGuidance;
    }

    public void setAudibleGuidance(boolean audibleGuidance) {
        this.audibleGuidance = audibleGuidance;
    }

    public boolean isHighContrast() {
        return highContrast;
    }

    public void setHighContrast(boolean highContrast) {
        this.highContrast = highContrast;
    }

    public boolean isLargeText() {
        return largeText;
    }

    public void setLargeText(boolean largeText) {
        this.largeText = largeText;
    }

    public boolean isVisualGuidance() {
        return visualGuidance;
    }

    public void setVisualGuidance(boolean visualGuidance) {
        this.visualGuidance = visualGuidance;
    }

    public boolean isVibrationGuidance() {
        return vibrationGuidance;
    }

    public void setVibrationGuidance(boolean vibrationGuidance) {
        this.vibrationGuidance = vibrationGuidance;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
