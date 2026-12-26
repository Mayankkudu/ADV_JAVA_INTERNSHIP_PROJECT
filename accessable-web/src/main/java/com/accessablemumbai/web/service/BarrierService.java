package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.BarrierResponse;
import com.accessablemumbai.web.dto.BarrierSubmissionRequest;
import com.accessablemumbai.web.dto.ReviewRequest;
import com.accessablemumbai.web.persistence.entity.AuditLogEntity;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.entity.VerificationDecision;
import com.accessablemumbai.web.persistence.entity.VerificationEntity;
import com.accessablemumbai.web.persistence.repository.AuditLogRepository;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.accessablemumbai.web.persistence.repository.VerificationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Manages user-submitted barrier reports and transactional admin verification. */
@Service
public class BarrierService {

    private final BarrierRepository barrierRepository;
    private final VerificationRepository verificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final PlaceRepository placeRepository;
    private final RouteEdgeRepository routeEdgeRepository;
    private final RouteNodeRepository routeNodeRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public BarrierService(
            BarrierRepository barrierRepository,
            VerificationRepository verificationRepository,
            AuditLogRepository auditLogRepository,
            PlaceRepository placeRepository,
            RouteEdgeRepository routeEdgeRepository,
            RouteNodeRepository routeNodeRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper) {
        this.barrierRepository = barrierRepository;
        this.verificationRepository = verificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.placeRepository = placeRepository;
        this.routeEdgeRepository = routeEdgeRepository;
        this.routeNodeRepository = routeNodeRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BarrierResponse submitBarrier(long userId, BarrierSubmissionRequest request) {
        validateSingleTargetExists(request.placeId(), request.edgeId(), request.nodeId());

        BarrierEntity entity = new BarrierEntity();
        entity.setUserId(userId);
        entity.setPlaceId(request.placeId());
        entity.setEdgeId(request.edgeId());
        entity.setNodeId(request.nodeId());
        entity.setBarrierType(request.barrierType().strip());
        entity.setDescription(request.description().strip());
        entity.setLatitude(request.latitude());
        entity.setLongitude(request.longitude());
        entity.setStatus(ReviewStatus.PENDING);

        BarrierEntity saved = barrierRepository.saveAndFlush(entity);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<BarrierResponse> listPublishedBarriers() {
        return barrierRepository.findByStatusOrderByReportedAtDescBarrierIdDesc(ReviewStatus.APPROVED).stream()
                .map(BarrierService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<BarrierResponse> listForAdmin(ReviewStatus status) {
        List<BarrierEntity> entities = status == null
                ? barrierRepository.findAllByOrderByReportedAtDescBarrierIdDesc()
                : barrierRepository.findByStatusOrderByReportedAtDescBarrierIdDesc(status);
        return entities.stream().map(BarrierService::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public BarrierResponse reviewBarrier(long barrierId, long reviewerId, ReviewRequest request) {
        UserEntity reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new AccessDeniedException("Admin user not found"));
        if (reviewer.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Only ADMIN users may review barriers");
        }

        BarrierEntity barrier = barrierRepository.findById(barrierId)
                .orElseThrow(() -> new ResourceNotFoundException("Barrier not found"));
        if (barrier.getStatus() != ReviewStatus.PENDING) {
            throw new ConflictException("Barrier has already been reviewed");
        }

        VerificationEntity verification = new VerificationEntity();
        verification.setBarrierId(barrier.getBarrierId());
        verification.setReviewerId(reviewer.getUserId());
        verification.setDecision(request.decision());
        verification.setRemarks(normalizeNotes(request.notes()));
        VerificationEntity savedVerification = verificationRepository.save(verification);

        ReviewStatus newStatus = request.decision() == VerificationDecision.APPROVED
                ? ReviewStatus.APPROVED
                : ReviewStatus.REJECTED;
        barrier.setStatus(newStatus);
        BarrierEntity savedBarrier = barrierRepository.save(barrier);

        AuditLogEntity audit = new AuditLogEntity();
        audit.setUserId(reviewer.getUserId());
        audit.setAction("BARRIER_" + request.decision().name());
        audit.setEntityType("BARRIER");
        audit.setEntityId(savedBarrier.getBarrierId());
        audit.setDetails(toAuditJson(savedVerification.getVerificationId(), request));
        auditLogRepository.save(audit);

        return toResponse(savedBarrier);
    }

    private void validateSingleTargetExists(Long placeId, Long edgeId, Long nodeId) {
        int count = (placeId != null ? 1 : 0) + (edgeId != null ? 1 : 0) + (nodeId != null ? 1 : 0);
        if (count != 1) {
            throw new BadRequestException("Barrier must target exactly one of placeId, edgeId, or nodeId");
        }
        if (placeId != null) {
            if (placeId <= 0 || !placeRepository.existsById(placeId)) {
                throw new ResourceNotFoundException("Target place not found");
            }
        } else if (edgeId != null) {
            if (edgeId <= 0 || !routeEdgeRepository.existsById(edgeId)) {
                throw new ResourceNotFoundException("Target route edge not found");
            }
        } else if (nodeId <= 0 || !routeNodeRepository.existsById(nodeId)) {
            throw new ResourceNotFoundException("Target route node not found");
        }
    }

    private String toAuditJson(Long verificationId, ReviewRequest request) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("verificationId", verificationId);
        details.put("decision", request.decision().name());
        if (request.notes() != null && !request.notes().isBlank()) {
            details.put("remarks", request.notes().strip());
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize audit details", ex);
        }
    }

    private static String normalizeNotes(String notes) {
        if (notes == null || notes.isBlank()) {
            return null;
        }
        return notes.strip();
    }

    private static BarrierResponse toResponse(BarrierEntity entity) {
        return new BarrierResponse(
                entity.getBarrierId(),
                entity.getUserId(),
                entity.getPlaceId(),
                entity.getEdgeId(),
                entity.getNodeId(),
                entity.getBarrierType(),
                entity.getDescription(),
                entity.getLatitude(),
                entity.getLongitude(),
                entity.getStatus().name(),
                entity.getReportedAt());
    }
}
