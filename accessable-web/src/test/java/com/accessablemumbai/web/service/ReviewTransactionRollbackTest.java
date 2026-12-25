package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.BarrierResponse;
import com.accessablemumbai.web.dto.BarrierSubmissionRequest;
import com.accessablemumbai.web.dto.ReviewRequest;
import com.accessablemumbai.web.dto.SurveyResponse;
import com.accessablemumbai.web.dto.SurveySubmissionRequest;
import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.SurveySubmissionEntity;
import com.accessablemumbai.web.persistence.entity.SurveyType;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.entity.VerificationDecision;
import com.accessablemumbai.web.persistence.repository.AuditLogRepository;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.SurveySubmissionRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.accessablemumbai.web.persistence.repository.VerificationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

/** Verifies real MySQL transaction rollback when any step in review approval fails. */
@SpringBootTest
class ReviewTransactionRollbackTest {

    @Autowired
    private SurveyService surveyService;

    @Autowired
    private BarrierService barrierService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private SurveySubmissionRepository surveyRepository;

    @Autowired
    private BarrierRepository barrierRepository;

    @Autowired
    private VerificationRepository verificationRepository;

    @MockitoSpyBean
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private final List<Long> createdSurveyIds = new ArrayList<>();
    private final List<Long> createdBarrierIds = new ArrayList<>();
    private final List<Long> createdPlaceIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        reset(auditLogRepository);
        createdSurveyIds.forEach(surveyRepository::deleteById);
        createdBarrierIds.forEach(barrierRepository::deleteById);
        createdPlaceIds.forEach(placeRepository::deleteById);
        createdUserIds.forEach(userRepository::deleteById);
        createdSurveyIds.clear();
        createdBarrierIds.clear();
        createdPlaceIds.clear();
        createdUserIds.clear();
    }

    @Test
    @WithMockUser(roles = {"ADMIN", "VOLUNTEER"})
    void surveyApprovalRollsBackCompletelyWhenAuditLogWriteFails() throws Exception {
        UserEntity volunteer = saveUser("qa_tx_vol@example.invalid", UserRole.VOLUNTEER);
        UserEntity admin = saveUser("qa_tx_admin@example.invalid", UserRole.ADMIN);
        PlaceEntity place = savePlace("Synthetic Tx Rollback Place", -920001L);

        SurveyResponse submitted = surveyService.submitSurvey(
                volunteer.getUserId(),
                new SurveySubmissionRequest(
                        SurveyType.PLACE,
                        place.getPlaceId(),
                        null,
                        null,
                        objectMapper.readTree("{\"overallAccessibilityStatus\":\"ACCESSIBLE\"}")));
        createdSurveyIds.add(submitted.surveyId());

        doThrow(new DataIntegrityViolationException("Simulated audit log failure"))
                .when(auditLogRepository).save(any());

        assertThrows(DataIntegrityViolationException.class, () -> surveyService.reviewSurvey(
                submitted.surveyId(),
                admin.getUserId(),
                new ReviewRequest(VerificationDecision.APPROVED, "Should roll back")));

        SurveySubmissionEntity persistedSurvey = surveyRepository.findById(submitted.surveyId()).orElseThrow();
        PlaceEntity persistedPlace = placeRepository.findById(place.getPlaceId()).orElseThrow();

        assertEquals(ReviewStatus.PENDING, persistedSurvey.getStatus());
        assertNull(persistedSurvey.getReviewedBy());
        assertNull(persistedSurvey.getReviewedAt());
        assertEquals(AccessibilityStatus.UNKNOWN, persistedPlace.getOverallAccessibilityStatus());
    }

    @Test
    @WithMockUser(roles = {"ADMIN", "USER"})
    void barrierApprovalRollsBackVerificationAndStatusWhenAuditLogWriteFails() {
        UserEntity reporter = saveUser("qa_tx_user@example.invalid", UserRole.USER);
        UserEntity admin = saveUser("qa_tx_admin2@example.invalid", UserRole.ADMIN);
        PlaceEntity place = savePlace("Synthetic Tx Barrier Place", -920002L);

        BarrierResponse submitted = barrierService.submitBarrier(
                reporter.getUserId(),
                new BarrierSubmissionRequest(
                        "OBSTACLE",
                        "Rollback test barrier",
                        new BigDecimal("19.2059442"),
                        new BigDecimal("72.8745916"),
                        place.getPlaceId(),
                        null,
                        null));
        createdBarrierIds.add(submitted.barrierId());

        doThrow(new DataIntegrityViolationException("Simulated audit log failure"))
                .when(auditLogRepository).save(any());

        assertThrows(DataIntegrityViolationException.class, () -> barrierService.reviewBarrier(
                submitted.barrierId(),
                admin.getUserId(),
                new ReviewRequest(VerificationDecision.APPROVED, "Should roll back")));

        BarrierEntity persistedBarrier = barrierRepository.findById(submitted.barrierId()).orElseThrow();
        assertEquals(ReviewStatus.PENDING, persistedBarrier.getStatus());
        assertTrue(verificationRepository.findByBarrierIdOrderByVerifiedAtDesc(submitted.barrierId()).isEmpty());
    }

    private UserEntity saveUser(String email, UserRole role) {
        UserEntity user = new UserEntity();
        user.setName("QA Tx User");
        user.setEmail(email);
        user.setPasswordHash("$2a$10$syntheticHashNotUsedForLogin");
        user.setRole(role);
        UserEntity saved = userRepository.saveAndFlush(user);
        createdUserIds.add(saved.getUserId());
        return saved;
    }

    private PlaceEntity savePlace(String name, long osmId) {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(osmId);
        place.setName(name);
        place.setCategory("park");
        place.setLatitude(new BigDecimal("19.2059442"));
        place.setLongitude(new BigDecimal("72.8745916"));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity saved = placeRepository.saveAndFlush(place);
        createdPlaceIds.add(saved.getPlaceId());
        return saved;
    }
}
