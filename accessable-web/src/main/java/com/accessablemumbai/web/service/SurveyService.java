package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.ReviewRequest;
import com.accessablemumbai.web.dto.SurveyResponse;
import com.accessablemumbai.web.dto.SurveySubmissionRequest;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.AuditLogEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.entity.SurveySubmissionEntity;
import com.accessablemumbai.web.persistence.entity.SurveyType;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.entity.VerificationDecision;
import com.accessablemumbai.web.persistence.repository.AuditLogRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import com.accessablemumbai.web.persistence.repository.SurveySubmissionRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Manages volunteer survey staging and transactional admin approval workflows. */
@Service
public class SurveyService {

    private final SurveySubmissionRepository surveyRepository;
    private final PlaceRepository placeRepository;
    private final RouteEdgeRepository routeEdgeRepository;
    private final RouteNodeRepository routeNodeRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public SurveyService(
            SurveySubmissionRepository surveyRepository,
            PlaceRepository placeRepository,
            RouteEdgeRepository routeEdgeRepository,
            RouteNodeRepository routeNodeRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            ObjectMapper objectMapper) {
        this.surveyRepository = surveyRepository;
        this.placeRepository = placeRepository;
        this.routeEdgeRepository = routeEdgeRepository;
        this.routeNodeRepository = routeNodeRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('VOLUNTEER', 'ADMIN')")
    public SurveyResponse submitSurvey(long userId, SurveySubmissionRequest request) {
        validateTarget(request.surveyType(), request.placeId(), request.edgeId(), request.nodeId());
        validatePayload(request.surveyType(), request.payload());

        SurveySubmissionEntity entity = new SurveySubmissionEntity();
        entity.setSubmissionUuid(UUID.randomUUID().toString());
        entity.setUserId(userId);
        entity.setSurveyType(request.surveyType());
        entity.setPlaceId(request.placeId());
        entity.setEdgeId(request.edgeId());
        entity.setNodeId(request.nodeId());
        entity.setPayload(serializeJson(request.payload()));
        entity.setStatus(ReviewStatus.PENDING);

        SurveySubmissionEntity saved = surveyRepository.saveAndFlush(entity);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('VOLUNTEER', 'ADMIN')")
    public List<SurveyResponse> listSurveys(long userId, UserRole role, ReviewStatus status) {
        List<SurveySubmissionEntity> entities;
        if (role == UserRole.ADMIN) {
            entities = status == null
                    ? surveyRepository.findAllByOrderBySubmittedAtDescSurveyIdDesc()
                    : surveyRepository.findByStatusOrderBySubmittedAtDescSurveyIdDesc(status);
        } else {
            entities = status == null
                    ? surveyRepository.findByUserIdOrderBySubmittedAtDescSurveyIdDesc(userId)
                    : surveyRepository.findByUserIdAndStatusOrderBySubmittedAtDescSurveyIdDesc(userId, status);
        }
        return entities.stream().map(this::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SurveyResponse reviewSurvey(long surveyId, long reviewerId, ReviewRequest request) {
        UserEntity reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new AccessDeniedException("Admin user not found"));
        if (reviewer.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Only ADMIN users may review surveys");
        }

        SurveySubmissionEntity survey = surveyRepository.findById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey submission not found"));
        if (survey.getStatus() != ReviewStatus.PENDING) {
            throw new ConflictException("Survey has already been reviewed");
        }

        Instant now = Instant.now();
        ReviewStatus newStatus = request.decision() == VerificationDecision.APPROVED
                ? ReviewStatus.APPROVED
                : ReviewStatus.REJECTED;

        survey.setStatus(newStatus);
        survey.setReviewedBy(reviewer.getUserId());
        survey.setReviewedAt(now);
        survey.setReviewNotes(normalizeNotes(request.notes()));

        if (request.decision() == VerificationDecision.APPROVED) {
            JsonNode payload = parseJson(survey.getPayload());
            applyApprovedPayload(survey, payload, now);
        }

        SurveySubmissionEntity savedSurvey = surveyRepository.save(survey);

        AuditLogEntity audit = new AuditLogEntity();
        audit.setUserId(reviewer.getUserId());
        audit.setAction("SURVEY_" + request.decision().name());
        audit.setEntityType("SURVEY_SUBMISSION");
        audit.setEntityId(savedSurvey.getSurveyId());
        audit.setDetails(serializeJson(buildAuditDetails(savedSurvey, request)));
        auditLogRepository.save(audit);

        return toResponse(savedSurvey);
    }

    private void applyApprovedPayload(SurveySubmissionEntity survey, JsonNode payload, Instant observedAt) {
        switch (survey.getSurveyType()) {
            case PLACE -> {
                PlaceEntity place = placeRepository.findById(survey.getPlaceId())
                        .orElseThrow(() -> new ResourceNotFoundException("Target place not found"));
                AccessibilityStatus status = extractAccessibilityStatus(payload);
                if (status != null) {
                    place.setOverallAccessibilityStatus(status);
                }
                placeRepository.save(place);
            }
            case EDGE -> {
                RouteEdgeEntity edge = routeEdgeRepository.findById(survey.getEdgeId())
                        .orElseThrow(() -> new ResourceNotFoundException("Target route edge not found"));
                AccessibilityStatus status = extractAccessibilityStatus(payload);
                if (status != null) {
                    edge.setAccessibilityStatus(status);
                }
                BigDecimal widthCm = extractNonNegativeDecimal(payload, "widthCm");
                if (widthCm != null) {
                    edge.setWidthCm(widthCm);
                }
                BigDecimal slopePercent = extractNonNegativeDecimal(payload, "slopePercent");
                if (slopePercent != null) {
                    if (slopePercent.compareTo(new BigDecimal("100")) > 0) {
                        throw new BadRequestException("slopePercent must be <= 100");
                    }
                    edge.setSlopePercent(slopePercent);
                }
                if (payload.has("hasStairs") && payload.get("hasStairs").isBoolean()) {
                    edge.setHasStairs(payload.get("hasStairs").asBoolean());
                }
                if (payload.has("hasTactilePaving") && payload.get("hasTactilePaving").isBoolean()) {
                    edge.setHasTactilePaving(payload.get("hasTactilePaving").asBoolean());
                }
                if (payload.has("hasOverheadObstacle") && payload.get("hasOverheadObstacle").isBoolean()) {
                    edge.setHasOverheadObstacle(payload.get("hasOverheadObstacle").asBoolean());
                }
                if (payload.has("hasOpenDrain") && payload.get("hasOpenDrain").isBoolean()) {
                    edge.setHasOpenDrain(payload.get("hasOpenDrain").asBoolean());
                }
                if (payload.has("hasOpenManhole") && payload.get("hasOpenManhole").isBoolean()) {
                    edge.setHasOpenManhole(payload.get("hasOpenManhole").asBoolean());
                }
                if (payload.has("surfaceCondition") && payload.get("surfaceCondition").isTextual()) {
                    edge.setSurfaceCondition(payload.get("surfaceCondition").asText().strip());
                }
                if (payload.has("blocked") && payload.get("blocked").isBoolean()) {
                    edge.setBlocked(payload.get("blocked").asBoolean());
                } else if (payload.has("isBlocked") && payload.get("isBlocked").isBoolean()) {
                    edge.setBlocked(payload.get("isBlocked").asBoolean());
                }
                edge.setSourceSurveyId(survey.getSurveyId());
                edge.setObservedAt(observedAt);
                routeEdgeRepository.save(edge);
            }
            case NODE -> {
                RouteNodeEntity node = routeNodeRepository.findById(survey.getNodeId())
                        .orElseThrow(() -> new ResourceNotFoundException("Target route node not found"));
                if (payload.has("hasAudibleSignal") && payload.get("hasAudibleSignal").isBoolean()) {
                    node.setHasAudibleSignal(payload.get("hasAudibleSignal").asBoolean());
                }
                if (payload.has("hasTrafficSignal") && payload.get("hasTrafficSignal").isBoolean()) {
                    node.setHasTrafficSignal(payload.get("hasTrafficSignal").asBoolean());
                }
                if (payload.has("hasTactileWarning") && payload.get("hasTactileWarning").isBoolean()) {
                    node.setHasTactileWarning(payload.get("hasTactileWarning").asBoolean());
                }
                if (payload.has("landmarkDescription") && payload.get("landmarkDescription").isTextual()) {
                    node.setLandmarkDescription(payload.get("landmarkDescription").asText().strip());
                }
                routeNodeRepository.save(node);
            }
        }
    }

    private void validateTarget(SurveyType surveyType, Long placeId, Long edgeId, Long nodeId) {
        int count = (placeId != null ? 1 : 0) + (edgeId != null ? 1 : 0) + (nodeId != null ? 1 : 0);
        if (count != 1) {
            throw new BadRequestException("Survey must target exactly one of placeId, edgeId, or nodeId");
        }
        switch (surveyType) {
            case PLACE -> {
                if (placeId == null || placeId <= 0) {
                    throw new BadRequestException("PLACE survey requires a positive placeId only");
                }
                if (!placeRepository.existsById(placeId)) {
                    throw new ResourceNotFoundException("Target place not found");
                }
            }
            case EDGE -> {
                if (edgeId == null || edgeId <= 0) {
                    throw new BadRequestException("EDGE survey requires a positive edgeId only");
                }
                if (!routeEdgeRepository.existsById(edgeId)) {
                    throw new ResourceNotFoundException("Target route edge not found");
                }
            }
            case NODE -> {
                if (nodeId == null || nodeId <= 0) {
                    throw new BadRequestException("NODE survey requires a positive nodeId only");
                }
                if (!routeNodeRepository.existsById(nodeId)) {
                    throw new ResourceNotFoundException("Target route node not found");
                }
            }
        }
    }

    private static void validatePayload(SurveyType surveyType, JsonNode payload) {
        if (payload == null || !payload.isObject() || payload.isEmpty()) {
            throw new BadRequestException("Survey payload must be a non-empty JSON object");
        }
        extractAccessibilityStatus(payload);
        if (surveyType == SurveyType.EDGE) {
            extractNonNegativeDecimal(payload, "widthCm");
            BigDecimal slope = extractNonNegativeDecimal(payload, "slopePercent");
            if (slope != null && slope.compareTo(new BigDecimal("100")) > 0) {
                throw new BadRequestException("slopePercent must be <= 100");
            }
        }
    }

    private static AccessibilityStatus extractAccessibilityStatus(JsonNode payload) {
        JsonNode node = payload.has("overallAccessibilityStatus")
                ? payload.get("overallAccessibilityStatus")
                : payload.get("accessibilityStatus");
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isTextual()) {
            throw new BadRequestException("accessibilityStatus must be a string");
        }
        try {
            return AccessibilityStatus.valueOf(node.asText().strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid accessibilityStatus: " + node.asText());
        }
    }

    private static BigDecimal extractNonNegativeDecimal(JsonNode payload, String fieldName) {
        JsonNode node = payload.get(fieldName);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isNumber()) {
            throw new BadRequestException(fieldName + " must be numeric");
        }
        BigDecimal value = node.decimalValue();
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException(fieldName + " must be non-negative");
        }
        return value;
    }

    private Map<String, Object> buildAuditDetails(SurveySubmissionEntity survey, ReviewRequest request) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("surveyType", survey.getSurveyType().name());
        if (survey.getPlaceId() != null) {
            details.put("placeId", survey.getPlaceId());
        }
        if (survey.getEdgeId() != null) {
            details.put("edgeId", survey.getEdgeId());
        }
        if (survey.getNodeId() != null) {
            details.put("nodeId", survey.getNodeId());
        }
        details.put("decision", request.decision().name());
        if (request.notes() != null && !request.notes().isBlank()) {
            details.put("reviewNotes", request.notes().strip());
        }
        return details;
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON", ex);
        }
    }

    private JsonNode parseJson(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored survey payload is not valid JSON", ex);
        }
    }

    private static String normalizeNotes(String notes) {
        if (notes == null || notes.isBlank()) {
            return null;
        }
        return notes.strip();
    }

    private SurveyResponse toResponse(SurveySubmissionEntity entity) {
        return new SurveyResponse(
                entity.getSurveyId(),
                entity.getSubmissionUuid(),
                entity.getUserId(),
                entity.getSurveyType(),
                entity.getPlaceId(),
                entity.getEdgeId(),
                entity.getNodeId(),
                parseJson(entity.getPayload()),
                entity.getStatus().name(),
                entity.getSubmittedAt(),
                entity.getReviewedBy(),
                entity.getReviewedAt(),
                entity.getReviewNotes());
    }
}
