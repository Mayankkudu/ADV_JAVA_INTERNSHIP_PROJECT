package com.accessablemumbai.web.controller;

import com.accessablemumbai.web.persistence.entity.AccessibilityStatus;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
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
    private BarrierRepository barrierRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void calculatesRouteAndRespectsApprovedBarriersAndAvoidUnknown() throws Exception {
        RouteNodeEntity node1 = saveNode(19.2050, 72.8740, "Start Gate");
        RouteNodeEntity node2 = saveNode(19.2055, 72.8745, "Mid Crossing");
        RouteNodeEntity node3 = saveNode(19.2060, 72.8750, "Destination Park");

        // Direct 1 -> 3 has UNKNOWN accessibility; 1 -> 2 -> 3 is ACCESSIBLE.
        RouteEdgeEntity unknownDirect = saveEdge(
                node1.getNodeId(), node3.getNodeId(), 30.0, AccessibilityStatus.UNKNOWN, null, null, false);
        RouteEdgeEntity accessible12 = saveEdge(
                node1.getNodeId(), node2.getNodeId(), 40.0, AccessibilityStatus.ACCESSIBLE, 140.0, 2.0, false);
        saveEdge(node2.getNodeId(), node3.getNodeId(), 40.0, AccessibilityStatus.ACCESSIBLE, 140.0, 2.0, false);

        // With avoidUnknown=false, shortest 30m UNKNOWN edge is usable with warning.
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
                .andExpect(jsonPath("$.warnings[0]").exists());

        // With avoidUnknown=true, takes 80m ACCESSIBLE detour.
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
                .andExpect(jsonPath("$.routeFound").value(true))
                .andExpect(jsonPath("$.totalDistanceMeters").value(80.0));

        // Approved barrier on accessible12 causes NO_ROUTE when avoidUnknown=true.
        UserEntity user = saveUser("qa_route_bar@example.invalid");
        BarrierEntity approvedBarrier = new BarrierEntity();
        approvedBarrier.setUserId(user.getUserId());
        approvedBarrier.setEdgeId(accessible12.getEdgeId());
        approvedBarrier.setBarrierType("BLOCKED");
        approvedBarrier.setDescription("Approved obstacle");
        approvedBarrier.setLatitude(new BigDecimal("19.2052"));
        approvedBarrier.setLongitude(new BigDecimal("72.8742"));
        approvedBarrier.setStatus(ReviewStatus.APPROVED);
        barrierRepository.saveAndFlush(approvedBarrier);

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
    void rejectsMissingEndpointsOrInvalidSlopeRange() throws Exception {
        mockMvc.perform(post("/api/routes/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxSlopePercent\": 120.0}"))
                .andExpect(status().isBadRequest());
    }

    private RouteNodeEntity saveNode(double lat, double lon, String landmark) {
        RouteNodeEntity node = new RouteNodeEntity();
        node.setLatitude(BigDecimal.valueOf(lat));
        node.setLongitude(BigDecimal.valueOf(lon));
        node.setLandmarkDescription(landmark);
        return routeNodeRepository.saveAndFlush(node);
    }

    private RouteEdgeEntity saveEdge(
            long fromNode,
            long toNode,
            double distanceM,
            AccessibilityStatus status,
            Double widthCm,
            Double slopePercent,
            boolean hasStairs) {
        RouteEdgeEntity edge = new RouteEdgeEntity();
        edge.setFromNode(fromNode);
        edge.setToNode(toNode);
        edge.setDistanceM(BigDecimal.valueOf(distanceM));
        edge.setAccessibilityStatus(status);
        edge.setWidthCm(widthCm == null ? null : BigDecimal.valueOf(widthCm));
        edge.setSlopePercent(slopePercent == null ? null : BigDecimal.valueOf(slopePercent));
        edge.setHasStairs(hasStairs);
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
