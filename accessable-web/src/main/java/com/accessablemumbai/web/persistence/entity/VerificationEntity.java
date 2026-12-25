package com.accessablemumbai.web.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** JPA entity mapped to the {@code verifications} table. */
@Entity
@Table(name = "verifications")
public class VerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "verification_id")
    private Long verificationId;

    @Column(name = "barrier_id", nullable = false)
    private Long barrierId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "decision",
            nullable = false,
            columnDefinition = "ENUM('APPROVED', 'REJECTED')")
    private VerificationDecision decision;

    @Column(name = "remarks", length = 1000)
    private String remarks;

    @Column(name = "verified_at", nullable = false, insertable = false, updatable = false)
    private Instant verifiedAt;

    public Long getVerificationId() {
        return verificationId;
    }

    public void setVerificationId(Long verificationId) {
        this.verificationId = verificationId;
    }

    public Long getBarrierId() {
        return barrierId;
    }

    public void setBarrierId(Long barrierId) {
        this.barrierId = barrierId;
    }

    public Long getReviewerId() {
        return reviewerId;
    }

    public void setReviewerId(Long reviewerId) {
        this.reviewerId = reviewerId;
    }

    public VerificationDecision getDecision() {
        return decision;
    }

    public void setDecision(VerificationDecision decision) {
        this.decision = decision;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }
}
