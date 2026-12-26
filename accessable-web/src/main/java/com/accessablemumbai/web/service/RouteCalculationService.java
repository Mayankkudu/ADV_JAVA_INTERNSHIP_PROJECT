package com.accessablemumbai.web.service;

import com.accessablemumbai.core.model.RouteEdge;
import com.accessablemumbai.core.model.RouteNode;
import com.accessablemumbai.core.model.RoutePreferences;
import com.accessablemumbai.core.model.RouteResult;
import com.accessablemumbai.core.routing.DijkstraRouter;
import com.accessablemumbai.web.dto.RouteCalculationRequest;
import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import com.accessablemumbai.web.persistence.entity.PreferencesEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import com.accessablemumbai.web.persistence.repository.BarrierRepository;
import com.accessablemumbai.web.persistence.repository.PlaceRepository;
import com.accessablemumbai.web.persistence.repository.PreferencesRepository;
import com.accessablemumbai.web.persistence.repository.RouteEdgeRepository;
import com.accessablemumbai.web.persistence.repository.RouteNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loads the routing graph and approved barriers from MySQL and delegates to {@link DijkstraRouter}. */
@Service
public class RouteCalculationService {

    private final RouteNodeRepository routeNodeRepository;
    private final RouteEdgeRepository routeEdgeRepository;
    private final PlaceRepository placeRepository;
    private final BarrierRepository barrierRepository;
    private final PreferencesRepository preferencesRepository;
    private final DijkstraRouter dijkstraRouter = new DijkstraRouter();

    public RouteCalculationService(
            RouteNodeRepository routeNodeRepository,
            RouteEdgeRepository routeEdgeRepository,
            PlaceRepository placeRepository,
            BarrierRepository barrierRepository,
            PreferencesRepository preferencesRepository) {
        this.routeNodeRepository = routeNodeRepository;
        this.routeEdgeRepository = routeEdgeRepository;
        this.placeRepository = placeRepository;
        this.barrierRepository = barrierRepository;
        this.preferencesRepository = preferencesRepository;
    }

    @Transactional(readOnly = true)
    public RouteResult calculate(RouteCalculationRequest request, Long authenticatedUserId) {
        validateEndpointArgs(
                request.startNodeId(),
                request.startPlaceId(),
                request.startLatitude(),
                request.startLongitude(),
                "start");
        validateEndpointArgs(
                request.endNodeId(),
                request.endPlaceId(),
                request.endLatitude(),
                request.endLongitude(),
                "destination");

        List<RouteNodeEntity> nodeEntities = routeNodeRepository.findAll();
        if (nodeEntities.isEmpty()) {
            // Validate referenced places still exist (404 if bad placeId), then return honest NO_ROUTE.
            if (request.startPlaceId() != null) {
                requirePlace(request.startPlaceId(), "start");
            }
            if (request.endPlaceId() != null) {
                requirePlace(request.endPlaceId(), "destination");
            }
            return new RouteResult(
                    false,
                    0.0,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of("No routing graph nodes are currently loaded in the database."),
                    "NO_ROUTE",
                    "No accessible route available because the pedestrian routing graph is empty.");
        }

        long startNodeId = resolveEndpointNodeId(
                request.startNodeId(),
                request.startPlaceId(),
                request.startLatitude(),
                request.startLongitude(),
                nodeEntities,
                "start");
        long endNodeId = resolveEndpointNodeId(
                request.endNodeId(),
                request.endPlaceId(),
                request.endLatitude(),
                request.endLongitude(),
                nodeEntities,
                "destination");

        RoutePreferences preferences = resolvePreferences(request, authenticatedUserId);

        List<RouteNode> nodes = nodeEntities.stream().map(RouteCalculationService::toCoreNode).toList();
        List<RouteEdge> edges = routeEdgeRepository.findAll().stream()
                .map(RouteCalculationService::toCoreEdge)
                .toList();

        Set<Long> blockedNodes = new HashSet<>();
        Set<Long> blockedEdges = new HashSet<>();
        for (BarrierEntity barrier : barrierRepository.findByStatusOrderByReportedAtDescBarrierIdDesc(ReviewStatus.APPROVED)) {
            if (barrier.getNodeId() != null) {
                blockedNodes.add(barrier.getNodeId());
            }
            if (barrier.getEdgeId() != null) {
                blockedEdges.add(barrier.getEdgeId());
            }
        }

        return dijkstraRouter.calculateRoute(nodes, edges, startNodeId, endNodeId, preferences, blockedNodes, blockedEdges);
    }

    private static void validateEndpointArgs(
            Long nodeId,
            Long placeId,
            BigDecimal latitude,
            BigDecimal longitude,
            String label) {
        if ((latitude != null) != (longitude != null)) {
            throw new BadRequestException("Both latitude and longitude are required for " + label + " coordinates");
        }
        if (nodeId == null && placeId == null && latitude == null) {
            throw new BadRequestException("Provide nodeId, placeId, or coordinates for " + label);
        }
    }

    private PlaceEntity requirePlace(Long placeId, String label) {
        if (placeId <= 0) {
            throw new ResourceNotFoundException("Requested " + label + " place not found");
        }
        return placeRepository.findById(placeId)
                .orElseThrow(() -> new ResourceNotFoundException("Requested " + label + " place not found"));
    }

    private long resolveEndpointNodeId(
            Long nodeId,
            Long placeId,
            BigDecimal latitude,
            BigDecimal longitude,
            List<RouteNodeEntity> allNodes,
            String label) {
        if (nodeId != null) {
            if (nodeId <= 0 || allNodes.stream().noneMatch(n -> n.getNodeId().equals(nodeId))) {
                throw new ResourceNotFoundException("Requested " + label + " route node not found");
            }
            return nodeId;
        }
        if (placeId != null) {
            PlaceEntity place = requirePlace(placeId, label);
            if (place.getEntranceNodeId() != null) {
                long entranceId = place.getEntranceNodeId();
                if (allNodes.stream().anyMatch(n -> n.getNodeId().equals(entranceId))) {
                    return entranceId;
                }
            }
            return findNearestNode(place.getLatitude().doubleValue(), place.getLongitude().doubleValue(), allNodes, label);
        }
        return findNearestNode(latitude.doubleValue(), longitude.doubleValue(), allNodes, label);
    }

    private static long findNearestNode(
            double lat,
            double lon,
            List<RouteNodeEntity> allNodes,
            String label) {
        return allNodes.stream()
                .min(Comparator.comparingDouble(
                        n -> haversineMeters(lat, lon, n.getLatitude().doubleValue(), n.getLongitude().doubleValue())))
                .map(RouteNodeEntity::getNodeId)
                .orElseThrow(() -> new ResourceNotFoundException("No route nodes available near " + label));
    }

    private RoutePreferences resolvePreferences(RouteCalculationRequest request, Long userId) {
        RoutePreferences base = RoutePreferences.defaults();
        if (userId != null) {
            PreferencesEntity saved = preferencesRepository.findById(userId).orElse(null);
            if (saved != null) {
                base = new RoutePreferences(
                        saved.isStepFree(),
                        saved.isAvoidUnknown(),
                        saved.getMinWidthCm() == null ? null : saved.getMinWidthCm().doubleValue(),
                        saved.getMaxSlopePercent() == null ? null : saved.getMaxSlopePercent().doubleValue(),
                        saved.isTactileGuidance(),
                        saved.isAudibleGuidance());
            }
        }
        return new RoutePreferences(
                request.stepFree() != null ? request.stepFree() : base.stepFree(),
                request.avoidUnknown() != null ? request.avoidUnknown() : base.avoidUnknown(),
                request.minWidthCm() != null ? Double.valueOf(request.minWidthCm().doubleValue()) : base.minWidthCm(),
                request.maxSlopePercent() != null
                        ? Double.valueOf(request.maxSlopePercent().doubleValue())
                        : base.maxSlopePercent(),
                request.tactileGuidance() != null ? request.tactileGuidance() : base.tactileGuidance(),
                request.audibleGuidance() != null ? request.audibleGuidance() : base.audibleGuidance());
    }

    private static RouteNode toCoreNode(RouteNodeEntity entity) {
        return new RouteNode(
                entity.getNodeId(),
                entity.getLatitude().doubleValue(),
                entity.getLongitude().doubleValue(),
                entity.getNodeType(),
                entity.getHasAudibleSignal(),
                entity.getHasTrafficSignal(),
                entity.getHasTactileWarning(),
                entity.getLandmarkDescription());
    }

    private static RouteEdge toCoreEdge(RouteEdgeEntity entity) {
        return new RouteEdge(
                entity.getEdgeId(),
                entity.getFromNode(),
                entity.getToNode(),
                false,
                entity.getDistanceM().doubleValue(),
                entity.getWidthCm() == null ? null : entity.getWidthCm().doubleValue(),
                entity.getSlopePercent() == null ? null : entity.getSlopePercent().doubleValue(),
                entity.getHasStairs(),
                entity.getHasTactilePaving(),
                entity.getHasOverheadObstacle(),
                entity.getHasOpenDrain(),
                entity.getHasOpenManhole(),
                entity.getSurfaceCondition(),
                Boolean.TRUE.equals(entity.getBlocked()),
                entity.getAccessibilityStatus().name(),
                entity.getSourceSurveyId());
    }

    private static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double earthRadiusM = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return earthRadiusM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
