package com.accessablemumbai.web.dto;

import com.accessablemumbai.web.persistence.entity.SurveyType;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

/** Request payload for {@code POST /api/surveys}. Must target exactly one entity matching {@code surveyType}. */
public record SurveySubmissionRequest(
        @NotNull(message = "surveyType is required")
        SurveyType surveyType,

        Long placeId,
        Long edgeId,
        Long nodeId,

        @NotNull(message = "payload is required")
        JsonNode payload) {
}
