package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RouteControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RouteNodeRepository routeNodeRepository;

    @Autowired
    private RouteEdgeRepository routeEdgeRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private BarrierRepository barrierRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void calculatesRouteAcrossNodesPlacesAndCoordinatesWithConstraints() throws Exception {
        RouteNodeEntity node1 = saveNode(19.2050, 72.8740, "Start Gate");
        RouteNodeEntity node2 = saveNode(19.2055, 72.8745, "Mid Crossing");
        RouteNodeEntity node3 = saveNode(19.2060, 72.8750, "Destination Park");

        PlaceEntity startPlace = savePlace("Route Start Clinic", -950001L, 19.20501, 72.87401, node1.getNodeId());
        PlaceEntity endPlace = savePlace("Route End Park", -950002L, 19.20599, 72.87499, null);

        // Direct 1 -> 3 has UNKNOWN accessibility; 1 -> 2 -> 3 is ACCESSIBLE.
        RouteEdgeEntity unknownDirect = saveEdge(
                node1.getNodeId(), node3.getNodeId(), 30.0, AccessibilityStatus.UNKNOWN, null, null, false, false);
        RouteEdgeEntity accessible12 = saveEdge(
                node1.getNodeId(), node2.getNodeId(), 40.0, AccessibilityStatus.ACCESSIBLE, 140.0, 2.0, false, false);
        saveEdge(node2.getNodeId(), node3.getNodeId(), 40.0, AccessibilityStatus.ACCESSIBLE, 140.0, 2.0, false, false);

        // 1. Node IDs with avoidUnknown=false: UNKNOWN is allowed (not treated as INACCESSIBLE).
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": false
                                }
                                """.formatted(node1.getNodeId(), node3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.totalDistanceMeters").value(30.0))
                .andExpect(jsonPath("$.edgeIds[0]").value(unknownDirect.getEdgeId()))
                .andExpect(jsonPath("$.coordinates.length()").value(2))
                .andExpect(jsonPath("$.directions.length()").value(2))
                .andExpect(jsonPath("$.warnings[0]").exists());

        // 2. Place IDs with avoidUnknown=true: takes 80m ACCESSIBLE detour.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startPlaceId": %d,
                                  "endPlaceId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true,
                                  "minWidthCm": 120.0,
                                  "maxSlopePercent": 5.0
                                }
                                """.formatted(startPlace.getPlaceId(), endPlace.getPlaceId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.totalDistanceMeters").value(80.0));

        // 3. Coordinate pairs resolve nearest nodes and honor width/slope constraints.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startLatitude": 19.2050,
                                  "startLongitude": 72.8740,
                                  "endLatitude": 19.2060,
                                  "endLongitude": 72.8750,
                                  "stepFree": true,
                                  "avoidUnknown": true,
                                  "minWidthCm": 160.0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        // 4. PENDING barrier does NOT block the route; APPROVED barrier DOES block it.
        UserEntity user = saveUser("qa_route_bar@example.invalid");
        BarrierEntity pendingBarrier = new BarrierEntity();
        pendingBarrier.setUserId(user.getUserId());
        pendingBarrier.setEdgeId(accessible12.getEdgeId());
        pendingBarrier.setBarrierType("BLOCKED");
        pendingBarrier.setDescription("Pending obstacle");
        pendingBarrier.setLatitude(new BigDecimal("19.2052"));
        pendingBarrier.setLongitude(new BigDecimal("72.8742"));
        pendingBarrier.setStatus(ReviewStatus.PENDING);
        barrierRepository.saveAndFlush(pendingBarrier);

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true
                                }
                                """.formatted(node1.getNodeId(), node3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true));

        pendingBarrier.setStatus(ReviewStatus.APPROVED);
        barrierRepository.saveAndFlush(pendingBarrier);

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true
                                }
                                """.formatted(node1.getNodeId(), node3.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));
    }

    @Test
    void excludesBlockedAndStairsEdgesForStepFreePreference() throws Exception {
        RouteNodeEntity node1 = saveNode(19.2070, 72.8750, "A");
        RouteNodeEntity node2 = saveNode(19.2075, 72.8755, "B");

        saveEdge(node1.getNodeId(), node2.getNodeId(), 25.0, AccessibilityStatus.ACCESSIBLE, 150.0, 1.0, false, true);
        saveEdge(node1.getNodeId(), node2.getNodeId(), 30.0, AccessibilityStatus.PARTIAL, 150.0, 0.0, true, false);

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": false
                                }
                                """.formatted(node1.getNodeId(), node2.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        // Allowing stairs (stepFree=false) uses the non-blocked stairs edge.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": false,
                                  "avoidUnknown": false
                                }
                                """.formatted(node1.getNodeId(), node2.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.totalDistanceMeters").value(30.0));
    }

    @Test
    void emptyGraphReturnsHonestNoRouteForValidCoordinatesAndPlaces() throws Exception {
        barrierRepository.deleteAll();
        routeEdgeRepository.deleteAll();
        placeRepository.deleteAll();
        routeNodeRepository.deleteAll();

        PlaceEntity startPlace = savePlace("Empty Graph Start", -950003L, 19.2050, 72.8740, null);
        PlaceEntity endPlace = savePlace("Empty Graph End", -950004L, 19.2060, 72.8750, null);

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startLatitude": 19.2050,
                                  "startLongitude": 72.8740,
                                  "endLatitude": 19.2060,
                                  "endLongitude": 72.8750
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"))
                .andExpect(jsonPath("$.coordinates.length()").value(0));

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startPlaceId": %d,
                                  "endPlaceId": %d
                                }
                                """.formatted(startPlace.getPlaceId(), endPlace.getPlaceId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));
    }

    @Test
    void rejectsIncompleteOrInvalidCoordinatesAndMissingEndpoints() throws Exception {
        // Incomplete start coordinate pair.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startLatitude": 19.2050,
                                  "endLatitude": 19.2060,
                                  "endLongitude": 72.8750
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Incomplete destination coordinate pair.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startLatitude": 19.2050,
                                  "startLongitude": 72.8740,
                                  "endLongitude": 72.8750
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Out-of-bounds latitude and slope > 100.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startLatitude": 95.0,
                                  "startLongitude": 72.8740,
                                  "endLatitude": 19.2060,
                                  "endLongitude": 72.8750,
                                  "maxSlopePercent": 120.0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.startLatitude").exists())
                .andExpect(jsonPath("$.fields.maxSlopePercent").exists());
    }

    @Test
    void respectsDisconnectedGraphsOneWayEdgesMissingAttributesAndNodeBarriers() throws Exception {
        RouteNodeEntity nodeA = saveNode(19.2080, 72.8760, "One-Way Start");
        RouteNodeEntity nodeB = saveNode(19.2083, 72.8763, "One-Way End");
        RouteNodeEntity nodeC = saveNode(19.2086, 72.8766, "Mid Node");
        RouteNodeEntity nodeD = saveNode(19.2089, 72.8769, "End Node");
        RouteNodeEntity island = saveNode(19.2095, 72.8775, "Disconnected Island");

        // Directed A -> B only (one-way).
        saveEdge(nodeA.getNodeId(), nodeB.getNodeId(), 35.0, AccessibilityStatus.ACCESSIBLE, 150.0, 2.0, false, false);

        // Two-hop path B -> C -> D where B -> C has missing (null) width & slope.
        saveEdge(nodeB.getNodeId(), nodeC.getNodeId(), 20.0, AccessibilityStatus.ACCESSIBLE, null, null, false, false);
        saveEdge(nodeC.getNodeId(), nodeD.getNodeId(), 20.0, AccessibilityStatus.ACCESSIBLE, 150.0, 2.0, false, false);

        // One-way A -> B succeeds; reverse B -> A returns NO_ROUTE.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": true
                                }
                                """.formatted(nodeA.getNodeId(), nodeB.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true));

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "stepFree": true,
                                  "avoidUnknown": false
                                }
                                """.formatted(nodeB.getNodeId(), nodeA.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        // Disconnected node returns NO_ROUTE even when graph is non-empty.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d
                                }
                                """.formatted(nodeA.getNodeId(), island.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        // Missing width/slope along B -> C: allowed with warning when avoidUnknown=false; excluded when true.
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "minWidthCm": 120.0,
                                  "maxSlopePercent": 5.0,
                                  "avoidUnknown": false
                                }
                                """.formatted(nodeB.getNodeId(), nodeD.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.warnings[0]").exists());

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "minWidthCm": 120.0,
                                  "maxSlopePercent": 5.0,
                                  "avoidUnknown": true
                                }
                                """.formatted(nodeB.getNodeId(), nodeD.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));

        // Approved barrier targeting intermediate nodeC blocks B -> D; PENDING barrier does not.
        UserEntity user = saveUser("qa_node_bar@example.invalid");
        BarrierEntity nodeBarrier = new BarrierEntity();
        nodeBarrier.setUserId(user.getUserId());
        nodeBarrier.setNodeId(nodeC.getNodeId());
        nodeBarrier.setBarrierType("BLOCKED_CROSSING");
        nodeBarrier.setDescription("Node barrier");
        nodeBarrier.setLatitude(new BigDecimal("19.2086"));
        nodeBarrier.setLongitude(new BigDecimal("72.8766"));
        nodeBarrier.setStatus(ReviewStatus.APPROVED);
        barrierRepository.saveAndFlush(nodeBarrier);

        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startNodeId": %d,
                                  "endNodeId": %d,
                                  "avoidUnknown": false
                                }
                                """.formatted(nodeB.getNodeId(), nodeD.getNodeId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeFound").value(false))
                .andExpect(jsonPath("$.verificationStatus").value("NO_ROUTE"));
    }

    private RouteNodeEntity saveNode(double lat, double lon, String landmark) {
        RouteNodeEntity node = new RouteNodeEntity();
        node.setLatitude(BigDecimal.valueOf(lat));
        node.setLongitude(BigDecimal.valueOf(lon));
        node.setLandmarkDescription(landmark);
        return routeNodeRepository.saveAndFlush(node);
    }

    private PlaceEntity savePlace(String name, long osmId, double lat, double lon, Long entranceNodeId) {
        PlaceEntity place = new PlaceEntity();
        place.setOsmId(osmId);
        place.setName(name);
        place.setCategory("park");
        place.setLatitude(BigDecimal.valueOf(lat));
        place.setLongitude(BigDecimal.valueOf(lon));
        place.setOverallAccessibilityStatus(AccessibilityStatus.UNKNOWN);
        place.setEntranceNodeId(entranceNodeId);
        return placeRepository.saveAndFlush(place);
    }

    private RouteEdgeEntity saveEdge(
            long fromNode,
            long toNode,
            double distanceM,
            AccessibilityStatus status,
            Double widthCm,
            Double slopePercent,
            boolean hasStairs,
            boolean blocked) {
        RouteEdgeEntity edge = new RouteEdgeEntity();
        edge.setFromNode(fromNode);
        edge.setToNode(toNode);
        edge.setDistanceM(BigDecimal.valueOf(distanceM));
        edge.setAccessibilityStatus(status);
        edge.setWidthCm(widthCm == null ? null : BigDecimal.valueOf(widthCm));
        edge.setSlopePercent(slopePercent == null ? null : BigDecimal.valueOf(slopePercent));
        edge.setHasStairs(hasStairs);
        edge.setBlocked(blocked);
        return routeEdgeRepository.saveAndFlush(edge);
    }

    private UserEntity saveUser(String email) {
        UserEntity user = new UserEntity();
        user.setName("QA Route User");
        user.setEmail(email);
        user.setPasswordHash("$2a$10$syntheticHashNotUsedForLogin");
        user.setRole(UserRole.USER);
        return userRepository.saveAndFlush(user);
    }
}
