package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.accessablemumbai.web.security.AppUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies MySQL persistence and routing behavior against the staged Thakur Village OSM pilot graph
 * (637 nodes, 1,420 directed edges), verification status transitions, and place category queries.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PilotGraphContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RouteNodeRepository routeNodeRepository;

    @Autowired
    private RouteEdgeRepository routeEdgeRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void stagedPilotGraphPersistsAndHonorsConnectedDisconnectedAndAvoidUnknownPolicies() throws Exception {
        Path stagingPath = resolveStagingGraphPath();
        JsonNode root = objectMapper.readTree(Files.readString(stagingPath));
        JsonNode stagedNodes = root.path("nodes");
        JsonNode stagedEdges = root.path("edges");

        assertEquals(637, stagedNodes.size(), "Expected 637 staged pilot route nodes");
        assertEquals(1420, stagedEdges.size(), "Expected 1,420 staged directed pilot route edges");

        Map<Long, RouteNodeEntity> nodeByOsmId = new HashMap<>();
        for (RouteNodeEntity existing : routeNodeRepository.findAll()) {
            if (existing.getOsmNodeId() != null) {
                nodeByOsmId.put(existing.getOsmNodeId(), existing);
            }
        }

        List<RouteNodeEntity> nodesToInsert = new ArrayList<>();
        for (JsonNode n : stagedNodes) {
            long osmId = n.path("osmNodeId").asLong();
            if (nodeByOsmId.containsKey(osmId)) {
                continue;
            }
            RouteNodeEntity entity = new RouteNodeEntity();
            entity.setOsmNodeId(osmId);
            entity.setLatitude(n.path("latitude").decimalValue());
            entity.setLongitude(n.path("longitude").decimalValue());
            entity.setNodeType(textOrNull(n.path("nodeType")));
            entity.setHasAudibleSignal(boolOrNull(n.path("hasAudibleSignal")));
            entity.setHasTrafficSignal(boolOrNull(n.path("hasTrafficSignal")));
            entity.setHasTactileWarning(boolOrNull(n.path("hasTactileWarning")));
            entity.setLandmarkDescription(textOrNull(n.path("landmarkDescription")));
            nodesToInsert.add(entity);
        }
        if (!nodesToInsert.isEmpty()) {
            for (RouteNodeEntity saved : routeNodeRepository.saveAll(nodesToInsert)) {
                nodeByOsmId.put(saved.getOsmNodeId(), saved);
            }
            routeNodeRepository.flush();
        }

        Set<String> existingDirectedEdges = new HashSet<>();
        for (RouteEdgeEntity existingEdge : routeEdgeRepository.findAll()) {
            existingDirectedEdges.add(existingEdge.getFromNode() + ":" + existingEdge.getToNode());
        }

        List<RouteEdgeEntity> edgesToInsert = new ArrayList<>();
        for (JsonNode e : stagedEdges) {
            RouteNodeEntity from = nodeByOsmId.get(e.path("fromOsmNodeId").asLong());
            RouteNodeEntity to = nodeByOsmId.get(e.path("toOsmNodeId").asLong());
            String key = from.getNodeId() + ":" + to.getNodeId();
            if (!existingDirectedEdges.add(key)) {
                continue;
            }
            RouteEdgeEntity edge = new RouteEdgeEntity();
            edge.setFromNode(from.getNodeId());
            edge.setToNode(to.getNodeId());
            edge.setDistanceM(e.path("distanceM").decimalValue());
            edge.setWidthCm(decimalOrNull(e.path("widthCm")));
            edge.setSlopePercent(decimalOrNull(e.path("slopePercent")));
            edge.setHasStairs(boolOrNull(e.path("hasStairs")));
            edge.setHasTactilePaving(boolOrNull(e.path("hasTactilePaving")));
            edge.setHasOverheadObstacle(boolOrNull(e.path("hasOverheadObstacle")));
            edge.setHasOpenDrain(boolOrNull(e.path("hasOpenDrain")));
            edge.setHasOpenManhole(boolOrNull(e.path("hasOpenManhole")));
            edge.setSurfaceCondition(textOrNull(e.path("surfaceCondition")));
            edge.setBlocked(boolOrNull(e.path("isBlocked")));
            edge.setAccessibilityStatus(AccessibilityStatus.valueOf(e.path("accessibilityStatus").asText("UNKNOWN")));
            edgesToInsert.add(edge);
        }
        if (!edgesToInsert.isEmpty()) {
            routeEdgeRepository.saveAll(edgesToInsert);
            routeEdgeRepository.flush();
        }

        long mainStartId = nodeByOsmId.get(245680404L).getNodeId();
        long mainEndId = nodeByOsmId.get(8571448810L).getNodeId();
        long fragmentAId = nodeByOsmId.get(349131639L).getNodeId();
        long fragmentBId = nodeByOsmId.get(2249268465L).getNodeId();

        // 1. Main component route with avoidUnknown=false returns UNVERIFIED route with explicit warnings.
        MvcResult unverifiedResult = mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": false
                                }
                                """.formatted(mainStartId, mainEndId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.totalDistanceMeters", greaterThan(0.0)))
                .andExpect(jsonPath("$.nodeIds[0]").value(mainStartId))
                .andExpect(jsonPath("$.warnings[0]").exists())
                .andReturn();

        JsonNode routeJson = objectMapper.readTree(unverifiedResult.getResponse().getContentAsString());
        assertEquals(routeJson.path("nodeIds").size(), routeJson.path("coordinates").size());
        assertEquals(routeJson.path("edgeIds").size() + 1, routeJson.path("directions").size());
        assertEquals(mainEndId, routeJson.path("nodeIds").get(routeJson.path("nodeIds").size() - 1).asLong());

        // 2. Main component route with avoidUnknown=true must exclude all UNKNOWN edges -> NO_ROUTE.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true
                                }
                                """.formatted(mainStartId, mainEndId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"))
                .andExpect(jsonPath("$.coordinates.length()").value(0))
                .andExpect(jsonPath("$.warnings[0]").exists());

        // 3. Disconnected boundary fragments return NO_ROUTE even when avoidUnknown=false.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": false,
                                  "avoidUnknown": false
                                }
                                """.formatted(mainStartId, fragmentAId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": false,
                                  "avoidUnknown": false
                                }
                                """.formatted(mainStartId, fragmentBId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));
    }

    @Test
    void routeVerificationStatusTransitionsAcrossUnverifiedPartiallyVerifiedAndVerified() throws Exception {
        UserEntity volunteer = saveUser("qa_pilot_vol@example.invalid", UserRole.VOLUNTEER);
        UserEntity admin = saveUser("qa_pilot_admin@example.invalid", UserRole.ADMIN);

        RouteNodeEntity n1 = saveNode(19.2041, 72.8741, "Gate 1");
        RouteNodeEntity n2 = saveNode(19.2043, 72.8743, "Corner 2");
        RouteNodeEntity n3 = saveNode(19.2045, 72.8745, "Clinic 3");

        RouteEdgeEntity e1 = saveUnknownEdge(n1.getNodeId(), n2.getNodeId(), 30.0);
        RouteEdgeEntity e2 = saveUnknownEdge(n2.getNodeId(), n3.getNodeId(), 45.0);

        // Both edges UNKNOWN -> UNVERIFIED
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "avoidUnknown": false
                                }
                                """.formatted(n1.getNodeId(), n3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"));

        // Approve edge 1 via volunteer survey + admin review -> PARTIALLY_VERIFIED
        long survey1 = submitAndApproveEdgeSurvey(volunteer, admin, e1.getEdgeId());
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "avoidUnknown": false
                                }
                                """.formatted(n1.getNodeId(), n3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.verificationStatus").value("PARTIALLY_VERIFIED"))
                .andExpect(jsonPath("$.warnings[0]").exists());

        // Approve edge 2 as well -> VERIFIED even with avoidUnknown=true
        long survey2 = submitAndApproveEdgeSurvey(volunteer, admin, e2.getEdgeId());
        assertTrue(survey1 > 0 && survey2 > 0);
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true,
                                  "minWidthCm": 120.0,
                                  "maxSlopePercent": 5.0
                                }
                                """.formatted(n1.getNodeId(), n3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.totalDistanceMeters").value(75.0))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.warnings.length()").value(0));
    }

    @Test
    void placeSearchSupportsClinicCategoryAndRejectsLegacySearchAlias() throws Exception {
        PlaceEntity clinic = new PlaceEntity();
        clinic.setOsmId(-960001L);
        clinic.setName("Thakur Village QA Health Clinic");
        clinic.setCategory("CLINIC");
        clinic.setLatitude(new BigDecimal("19.2061234"));
        clinic.setLongitude(new BigDecimal("72.8746789"));
        clinic.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity savedClinic = placeRepository.saveAndFlush(clinic);

        PlaceEntity park = new PlaceEntity();
        park.setOsmId(-960002L);
        park.setName("Thakur Village QA Park");
        park.setCategory("park");
        park.setLatitude(new BigDecimal("19.2065000"));
        park.setLongitude(new BigDecimal("72.8750000"));
        park.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        PlaceEntity savedPark = placeRepository.saveAndFlush(park);

        mockMvc.perform(get("/api/places").param("category", "CLINIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(savedClinic.getPlaceId().intValue())))
                .andExpect(jsonPath("$[*].id", not(hasItem(savedPark.getPlaceId().intValue()))));

        mockMvc.perform(get("/api/places")
                        .param("query", "QA Health")
                        .param("category", "CLINIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(savedClinic.getPlaceId()))
                .andExpect(jsonPath("$[0].category").value("CLINIC"))
                .andExpect(jsonPath("$[0].accessibilityStatus").value("UNKNOWN"));

        // Frozen contract: /api/places/search is obsolete and must NOT exist.
        mockMvc.perform(get("/api/places/search"))
                .andExpect(status().is4xxClientError());
    }

    private long submitAndApproveEdgeSurvey(UserEntity volunteer, UserEntity admin, long edgeId) throws Exception {
        MvcResult submit = mockMvc.perform(post("/api/surveys")
                        .with(user(AppUserPrincipal.from(volunteer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "surveyType": "EDGE",
                                  "edgeId": %d,
                                  "payload": {
                                    "accessibilityStatus": "ACCESSIBLE",
                                    "widthCm": 150.0,
                                    "slopePercent": 2.0,
                                    "hasStairs": false
                                  }
                                }
                                """.formatted(edgeId)))
                .andExpect(status().isCreated())
                .andReturn();

        long surveyId = objectMapper.readTree(submit.getResponse().getContentAsString()).path("surveyId").asLong();

        mockMvc.perform(post("/api/admin/surveys/{id}/review", surveyId)
                        .with(user(AppUserPrincipal.from(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"notes\":\"Field verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        return surveyId;
    }

    private RouteNodeEntity saveNode(double lat, double lon, String landmark) {
        RouteNodeEntity node = new RouteNodeEntity();
        node.setLatitude(BigDecimal.valueOf(lat));
        node.setLongitude(BigDecimal.valueOf(lon));
        node.setLandmarkDescription(landmark);
        return routeNodeRepository.saveAndFlush(node);
    }

    private RouteEdgeEntity saveUnknownEdge(long fromNode, long toNode, double distanceM) {
        RouteEdgeEntity edge = new RouteEdgeEntity();
        edge.setFromNode(fromNode);
        edge.setToNode(toNode);
        edge.setDistanceM(BigDecimal.valueOf(distanceM));
        edge.setAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        return routeEdgeRepository.saveAndFlush(edge);
    }

    private UserEntity saveUser(String email, UserRole role) {
        UserEntity user = new UserEntity();
        user.setName("QA Pilot User");
        user.setEmail(email);
        user.setPasswordHash("$2a$10$syntheticHashNotUsedForLogin");
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private static Path resolveStagingGraphPath() {
        Path fromModule = Path.of("../data/osm/staging/osm_pilot_route_graph_staging.json");
        if (Files.exists(fromModule)) {
            return fromModule;
        }
        return Path.of("data/osm/staging/osm_pilot_route_graph_staging.json");
    }

    private static String textOrNull(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asText();
    }

    private static Boolean boolOrNull(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asBoolean();
    }

    private static BigDecimal decimalOrNull(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.decimalValue();
    }
}
