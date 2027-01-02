package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.AuditLogEntity;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.entity.SurveySubmissionEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.entity.VerificationDecision;
import com.accessablemumbai.web.persistence.entity.VerificationEntity;
import com.accessablemumbai.web.persistence.repository.AuditLogRepository;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import com.accessablemumbai.web.persistence.repository.SurveySubmissionRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.accessablemumbai.web.persistence.repository.VerificationRepository;
import com.accessablemumbai.web.security.AppUserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SurveyAndBarrierWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private RouteNodeRepository routeNodeRepository;

    @Autowired
    private RouteEdgeRepository routeEdgeRepository;

    @Autowired
    private SurveySubmissionRepository surveyRepository;

    @Autowired
    private BarrierRepository barrierRepository;

    @Autowired
    private VerificationRepository verificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void surveyRemainsPendingUntilAdminApprovalUpdatesTargetAndLogsAudit() throws Exception {
        UserEntity volunteer = saveUser("qa_vol_wf@example.invalid", UserRole.VOLUNTEER);
        UserEntity admin = saveUser("qa_admin_wf@example.invalid", UserRole.ADMIN);
        PlaceEntity place = savePlace("Synthetic Survey Place", -910001L);

        // Multiple targets must be rejected (400).
        mockMvc.perform(post("/api/surveys")
                        .with(user(AppUserPrincipal.from(volunteer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "surveyType": "PLACE",
                                  "placeId": %d,
                                  "nodeId": 1,
                                  "payload": {"overallAccessibilityStatus": "ACCESSIBLE"}
                                }
                                """.formatted(place.getPlaceId())))
                .andExpect(status().isBadRequest());

        // Valid volunteer submission stays PENDING and does NOT mutate live place yet.
        MvcResult submitResult = mockMvc.perform(post("/api/surveys")
                        .with(user(AppUserPrincipal.from(volunteer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "surveyType": "PLACE",
                                  "placeId": %d,
                                  "userId": %d,
                                  "status": "APPROVED",
                                  "payload": {"overallAccessibilityStatus": "ACCESSIBLE"}
                                }
                                """.formatted(place.getPlaceId(), admin.getUserId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.userId").value(volunteer.getUserId()))
                .andReturn();

        Long surveyId = extractLongField(submitResult, "surveyId");
        PlaceEntity unchangedPlace = placeRepository.findById(place.getPlaceId()).orElseThrow();
        assertEquals(AccessibilityStatus.UNKNOWN, unchangedPlace.getOverallAccessibilityStatus());

        // Volunteer cannot approve their own survey.
        mockMvc.perform(post("/api/admin/surveys/{id}/review", surveyId)
                        .with(user(AppUserPrincipal.from(volunteer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        // Admin approves survey -> updates survey, place status, and writes audit log.
        mockMvc.perform(post("/api/admin/surveys/{id}/review", surveyId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"notes\":\"Verified step-free ramp\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy").value(admin.getUserId()));

        SurveySubmissionEntity approvedSurvey = surveyRepository.findById(surveyId).orElseThrow();
        assertEquals(ReviewStatus.APPROVED, approvedSurvey.getStatus());
        assertNotNull(approvedSurvey.getReviewedAt());

        PlaceEntity updatedPlace = placeRepository.findById(place.getPlaceId()).orElseThrow();
        assertEquals(AccessibilityStatus.ACCESSIBLE, updatedPlace.getOverallAccessibilityStatus());

        List<AuditLogEntity> audits = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDescLogIdDesc("SURVEY_SUBMISSION", surveyId);
        assertEquals(1, audits.size());
        assertEquals("SURVEY_APPROVED", audits.get(0).getAction());
        assertEquals(admin.getUserId(), audits.get(0).getUserId());
    }

    @Test
    void edgeSurveyApprovalUpdatesEdgeProvenanceAndAttributes() throws Exception {
        UserEntity volunteer = saveUser("qa_vol_edge@example.invalid", UserRole.VOLUNTEER);
        UserEntity admin = saveUser("qa_admin_edge@example.invalid", UserRole.ADMIN);
        RouteNodeEntity nodeA = saveNode(19.2050, 72.8740);
        RouteNodeEntity nodeB = saveNode(19.2055, 72.8745);
        RouteEdgeEntity edge = saveEdge(nodeA.getNodeId(), nodeB.getNodeId());

        MvcResult submitResult = mockMvc.perform(post("/api/surveys")
                        .with(user(AppUserPrincipal.from(volunteer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "surveyType": "EDGE",
                                  "edgeId": %d,
                                  "payload": {
                                    "accessibilityStatus": "PARTIAL",
                                    "widthCm": 135.00,
                                    "slopePercent": 4.50,
                                    "hasTactilePaving": true
                                  }
                                }
                                """.formatted(edge.getEdgeId())))
                .andExpect(status().isCreated())
                .andReturn();

        Long surveyId = extractLongField(submitResult, "surveyId");

        mockMvc.perform(post("/api/admin/surveys/{id}/review", surveyId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        RouteEdgeEntity updated = routeEdgeRepository.findById(edge.getEdgeId()).orElseThrow();
        assertEquals(AccessibilityStatus.PARTIAL, updated.getAccessibilityStatus());
        assertEquals(0, new BigDecimal("135.00").compareTo(updated.getWidthCm()));
        assertEquals(0, new BigDecimal("4.50").compareTo(updated.getSlopePercent()));
        assertEquals(Boolean.TRUE, updated.getHasTactilePaving());
        assertEquals(surveyId, updated.getSourceSurveyId());
        assertNotNull(updated.getObservedAt());
    }

    @Test
    void barrierRemainsUnpublishedUntilAdminApprovalCreatesVerificationAndAuditLog() throws Exception {
        UserEntity reporter = saveUser("qa_reporter@example.invalid", UserRole.USER);
        UserEntity admin = saveUser("qa_admin_bar@example.invalid", UserRole.ADMIN);
        PlaceEntity place = savePlace("Synthetic Barrier Place", -910002L);

        // Zero targets must be rejected (400).
        mockMvc.perform(post("/api/barriers")
                        .with(user(AppUserPrincipal.from(reporter)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "barrierType": "BROKEN_RAMP",
                                  "description": "Missing target",
                                  "latitude": 19.2059,
                                  "longitude": 72.8745
                                }
                                """))
                .andExpect(status().isBadRequest());

        MvcResult submitResult = mockMvc.perform(post("/api/barriers")
                        .with(user(AppUserPrincipal.from(reporter)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "barrierType": "BLOCKED_SIDEWALK",
                                  "description": "Construction debris blocking ramp",
                                  "latitude": 19.2059,
                                  "longitude": 72.8745,
                                  "placeId": %d
                                }
                                """.formatted(place.getPlaceId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        Long barrierId = extractLongField(submitResult, "barrierId");

        // Public GET /api/barriers must NOT expose PENDING barriers.
        mockMvc.perform(get("/api/barriers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].barrierId", not(hasItem(barrierId.intValue()))));

        // Admin approves barrier -> creates verification, updates status, logs audit, publishes to GET /api/barriers.
        mockMvc.perform(post("/api/admin/barriers/{id}/review", barrierId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"notes\":\"Confirmed on site\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        BarrierEntity approved = barrierRepository.findById(barrierId).orElseThrow();
        assertEquals(ReviewStatus.APPROVED, approved.getStatus());

        List<VerificationEntity> verifications = verificationRepository.findByBarrierIdOrderByVerifiedAtDesc(barrierId);
        assertEquals(1, verifications.size());
        assertEquals(VerificationDecision.APPROVED, verifications.get(0).getDecision());
        assertEquals(admin.getUserId(), verifications.get(0).getReviewerId());

        List<AuditLogEntity> audits = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDescLogIdDesc("BARRIER", barrierId);
        assertEquals(1, audits.size());
        assertEquals("BARRIER_APPROVED", audits.get(0).getAction());

        mockMvc.perform(get("/api/barriers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].barrierId", hasItem(barrierId.intValue())));
    }

    @Test
    void volunteerListIsScopedToOwnSubmissionsWhileAdminCanFilterAndReject() throws Exception {
        UserEntity volunteerA = saveUser("qa_vol_a@example.invalid", UserRole.VOLUNTEER);
        UserEntity volunteerB = saveUser("qa_vol_b@example.invalid", UserRole.VOLUNTEER);
        UserEntity admin = saveUser("qa_admin_reject@example.invalid", UserRole.ADMIN);
        PlaceEntity place = savePlace("Synthetic Rejection Place", -910003L);

        MvcResult submitSurvey = mockMvc.perform(post("/api/surveys")
                        .with(user(AppUserPrincipal.from(volunteerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "surveyType": "PLACE",
                                  "placeId": %d,
                                  "payload": {"overallAccessibilityStatus": "ACCESSIBLE"}
                                }
                                """.formatted(place.getPlaceId())))
                .andExpect(status().isCreated())
                .andReturn();
        Long surveyId = extractLongField(submitSurvey, "surveyId");

        // Volunteer A sees their submission; Volunteer B does NOT; ADMIN sees it in /api/admin/surveys?status=PENDING.
        mockMvc.perform(get("/api/surveys").with(user(AppUserPrincipal.from(volunteerA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].surveyId", hasItem(surveyId.intValue())));

        mockMvc.perform(get("/api/surveys").with(user(AppUserPrincipal.from(volunteerB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].surveyId", not(hasItem(surveyId.intValue()))));

        mockMvc.perform(get("/api/admin/surveys")
                        .param("status", "PENDING")
                        .with(user(AppUserPrincipal.from(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].surveyId", hasItem(surveyId.intValue())));

        // Admin rejects survey -> target place stays UNKNOWN, status becomes REJECTED, audit log written.
        mockMvc.perform(post("/api/admin/surveys/{id}/review", surveyId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"notes\":\"Insufficient photo proof\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertEquals(AccessibilityStatus.UNKNOWN, placeRepository.findById(place.getPlaceId()).orElseThrow().getOverallAccessibilityStatus());
        List<AuditLogEntity> surveyAudits = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDescLogIdDesc("SURVEY_SUBMISSION", surveyId);
        assertEquals("SURVEY_REJECTED", surveyAudits.get(0).getAction());

        // User submits barrier, ADMIN rejects -> hidden from public GET /api/barriers, verification & audit recorded.
        UserEntity reporter = saveUser("qa_reporter_reject@example.invalid", UserRole.USER);
        MvcResult submitBarrier = mockMvc.perform(post("/api/barriers")
                        .with(user(AppUserPrincipal.from(reporter)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "barrierType": "UNCONFIRMED",
                                  "description": "Duplicate unverified barrier report",
                                  "latitude": 19.2059,
                                  "longitude": 72.8745,
                                  "placeId": %d
                                }
                                """.formatted(place.getPlaceId())))
                .andExpect(status().isCreated())
                .andReturn();
        Long barrierId = extractLongField(submitBarrier, "barrierId");

        mockMvc.perform(post("/api/admin/barriers/{id}/review", barrierId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"notes\":\"Could not verify\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        List<VerificationEntity> verifications = verificationRepository.findByBarrierIdOrderByVerifiedAtDesc(barrierId);
        assertEquals(VerificationDecision.REJECTED, verifications.get(0).getDecision());

        List<AuditLogEntity> barrierAudits = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDescLogIdDesc("BARRIER", barrierId);
        assertEquals("BARRIER_REJECTED", barrierAudits.get(0).getAction());

        mockMvc.perform(get("/api/barriers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].barrierId", not(hasItem(barrierId.intValue()))));
    }

    private UserEntity saveUser(String email, UserRole role) {
        UserEntity user = new UserEntity();
        user.setName("QA User");
        user.setEmail(email);
        user.setPasswordHash("$2a$10$syntheticHashNotUsedForLogin");
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private PlaceEntity savePlace(String name, long osmId) {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(osmId);
        place.setName(name);
        place.setCategory("park");
        place.setLatitude(new BigDecimal("19.2059442"));
        place.setLongitude(new BigDecimal("72.8745916"));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        return placeRepository.saveAndFlush(place);
    }

    private RouteNodeEntity saveNode(double lat, double lon) {
        RouteNodeEntity node = new RouteNodeEntity();
        node.setLatitude(BigDecimal.valueOf(lat));
        node.setLongitude(BigDecimal.valueOf(lon));
        return routeNodeRepository.saveAndFlush(node);
    }

    private RouteEdgeEntity saveEdge(long fromNode, long toNode) {
        RouteEdgeEntity edge = new RouteEdgeEntity();
        edge.setFromNode(fromNode);
        edge.setToNode(toNode);
        edge.setDistanceM(new BigDecimal("25.00"));
        edge.setAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        return routeEdgeRepository.saveAndFlush(edge);
    }

    private static Long extractLongField(MvcResult result, String field) throws Exception {
        String body = result.getResponse().getContentAsString();
        String pattern = "\"" + field + "\":";
        int idx = body.indexOf(pattern);
        if (idx < 0) {
            throw new IllegalStateException("Missing field " + field + " in " + body);
        }
        int start = idx + pattern.length();
        int end = start;
        while (end < body.length() && Character.isDigit(body.charAt(end))) {
            end++;
        }
        return Long.parseLong(body.substring(start, end));
    }
}
