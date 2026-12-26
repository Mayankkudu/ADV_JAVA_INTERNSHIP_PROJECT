package com.accessablemumbai.web.persistence.entity;

/** Review workflow status stored in {@code barriers.status} and {@code survey_submissions.status}. */
public enum ReviewStatus {
    PENDING,
    APPROVED,
    REJECTED
}
