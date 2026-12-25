package com.accessablemumbai.web.dto;

import com.accessablemumbai.web.persistence.entity.SurveyType;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/** Response payload for survey submissions and review outcomes. */
public record SurveyResponse(
        Long surveyId,
        String submissionUuid,
        Long userId,
        SurveyType surveyType,
        Long placeId,
        Long edgeId,
        Long nodeId,
        JsonNode payload,
        String status,
        Instant submittedAt,
        Long reviewedBy,
        Instant reviewedAt,
        String reviewNotes) {
}
