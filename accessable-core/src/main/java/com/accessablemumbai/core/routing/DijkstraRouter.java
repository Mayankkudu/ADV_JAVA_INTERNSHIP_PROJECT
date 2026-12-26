package com.accessablemumbai.core.routing;

import com.accessablemumbai.core.model.Coordinate;
import com.accessablemumbai.core.model.RouteEdge;
import com.accessablemumbai.core.model.RouteNode;
import com.accessablemumbai.core.model.RoutePreferences;
import com.accessablemumbai.core.model.RouteResult;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Shortest-path accessibility router backed by Dijkstra's algorithm.
 *
 * <p>Uses an explicit adjacency map, {@link PriorityQueue}, {@link HashSet} visited set,
 * distance map, and predecessor map while honoring one-way edges, passability, step-free,
 * width, slope, and avoid-unknown preferences.
 */
public class DijkstraRouter {

    private static final String STATUS_UNKNOWN = "UNKNOWN";
    private static final String STATUS_UNAVAILABLE = "UNAVAILABLE";
    private static final String STATUS_INACCESSIBLE = "INACCESSIBLE";
    private static final String STATUS_PARTIAL = "PARTIAL";

    public RouteResult calculateRoute(
            Collection<RouteNode> nodes,
            Collection<RouteEdge> edges,
            long startNodeId,
            long endNodeId,
            RoutePreferences preferences) {
        return calculateRoute(nodes, edges, startNodeId, endNodeId, preferences, Set.of(), Set.of());
    }

    public RouteResult calculateRoute(
            Collection<RouteNode> nodes,
            Collection<RouteEdge> edges,
            long startNodeId,
            long endNodeId,
            RoutePreferences preferences,
            Set<Long> blockedNodeIds,
            Set<Long> blockedEdgeIds) {
        Objects.requireNonNull(nodes, "nodes must not be null");
        Objects.requireNonNull(edges, "edges must not be null");
        RoutePreferences prefs = preferences == null ? RoutePreferences.defaults() : preferences;
        Set<Long> blockedNodes = blockedNodeIds == null ? Set.of() : blockedNodeIds;
        Set<Long> blockedEdges = blockedEdgeIds == null ? Set.of() : blockedEdgeIds;

        Map<Long, RouteNode> nodeById = new HashMap<>();
        for (RouteNode node : nodes) {
            nodeById.put(node.nodeId(), node);
        }

        if (!nodeById.containsKey(startNodeId) || !nodeById.containsKey(endNodeId)) {
            return noRoute(
                    "Start or destination node does not exist in the routing graph.",
                    List.of("Unknown start or destination node."));
        }
        if (blockedNodes.contains(startNodeId) || blockedNodes.contains(endNodeId)) {
            return noRoute(
                    "Start or destination node is currently blocked by an approved barrier.",
                    List.of("Endpoint blocked by an active approved barrier."));
        }
        if (startNodeId == endNodeId) {
            RouteNode single = nodeById.get(startNodeId);
            return new RouteResult(
                    true,
                    0.0,
                    List.of(startNodeId),
                    List.of(),
                    List.of(new Coordinate(single.latitude(), single.longitude())),
                    List.of("Start and destination are at the same location" + formatLandmarkSuffix(single) + "."),
                    List.of(),
                    "VERIFIED",
                    "You are already at your destination.");
        }

        Map<Long, List<DirectedStep>> adjacency = new HashMap<>();
        Set<String> exclusionReasons = new LinkedHashSet<>();

        for (RouteEdge edge : edges) {
            if (!nodeById.containsKey(edge.fromNodeId()) || !nodeById.containsKey(edge.toNodeId())) {
                continue;
            }
            EdgeEvaluation eval = evaluateEdge(edge, prefs, blockedNodes, blockedEdges);
            if (!eval.usable()) {
                exclusionReasons.add(eval.reason());
                continue;
            }
            adjacency.computeIfAbsent(edge.fromNodeId(), k -> new ArrayList<>())
                    .add(new DirectedStep(edge.toNodeId(), edge, eval.warnings()));
            if (edge.bidirectional()) {
                adjacency.computeIfAbsent(edge.toNodeId(), k -> new ArrayList<>())
                        .add(new DirectedStep(edge.fromNodeId(), edge, eval.warnings()));
            }
        }

        Map<Long, Double> distanceMap = new HashMap<>();
        Map<Long, Predecessor> predecessorMap = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        PriorityQueue<NodeDistance> queue = new PriorityQueue<>(Comparator.comparingDouble(NodeDistance::distance));

        distanceMap.put(startNodeId, 0.0);
        queue.add(new NodeDistance(startNodeId, 0.0));

        while (!queue.isEmpty()) {
            NodeDistance current = queue.poll();
            long currentNodeId = current.nodeId();
            if (!visited.add(currentNodeId)) {
                continue;
            }
            if (currentNodeId == endNodeId) {
                break;
            }

            List<DirectedStep> neighbors = adjacency.getOrDefault(currentNodeId, List.of());
            for (DirectedStep step : neighbors) {
                if (visited.contains(step.targetNodeId())) {
                    continue;
                }
                double candidateDistance = current.distance() + step.edge().distanceMeters();
                double knownDistance = distanceMap.getOrDefault(step.targetNodeId(), Double.POSITIVE_INFINITY);
                if (candidateDistance < knownDistance) {
                    distanceMap.put(step.targetNodeId(), candidateDistance);
                    predecessorMap.put(step.targetNodeId(), new Predecessor(currentNodeId, step));
                    queue.add(new NodeDistance(step.targetNodeId(), candidateDistance));
                }
            }
        }

        if (!predecessorMap.containsKey(endNodeId)) {
            return noRoute(
                    "No accessible route found matching the selected preferences.",
                    List.copyOf(exclusionReasons));
        }

        return buildRouteResult(startNodeId, endNodeId, nodeById, distanceMap.get(endNodeId), predecessorMap, prefs);
    }

    private RouteResult buildRouteResult(
            long startNodeId,
            long endNodeId,
            Map<Long, RouteNode> nodeById,
            double totalDistance,
            Map<Long, Predecessor> predecessorMap,
            RoutePreferences prefs) {
        List<Long> reversedNodeIds = new ArrayList<>();
        List<DirectedStep> reversedSteps = new ArrayList<>();

        long cursor = endNodeId;
        reversedNodeIds.add(cursor);
        while (cursor != startNodeId) {
            Predecessor pred = predecessorMap.get(cursor);
            reversedSteps.add(pred.step());
            cursor = pred.previousNodeId();
            reversedNodeIds.add(cursor);
        }

        Collections.reverse(reversedNodeIds);
        Collections.reverse(reversedSteps);

        List<Coordinate> coordinates = new ArrayList<>(reversedNodeIds.size());
        for (Long nodeId : reversedNodeIds) {
            RouteNode node = nodeById.get(nodeId);
            coordinates.add(new Coordinate(node.latitude(), node.longitude()));
        }

        List<Long> edgeIds = new ArrayList<>(reversedSteps.size());
        List<String> directions = new ArrayList<>(reversedSteps.size() + 1);
        Set<String> warnings = new LinkedHashSet<>();

        RouteNode startNode = nodeById.get(startNodeId);
        directions.add("Start" + formatLandmarkSuffix(startNode) + formatNodeCues(startNode, prefs) + ".");

        int verifiedEdges = 0;
        for (int i = 0; i < reversedSteps.size(); i++) {
            DirectedStep step = reversedSteps.get(i);
            RouteEdge edge = step.edge();
            RouteNode targetNode = nodeById.get(step.targetNodeId());
            edgeIds.add(edge.edgeId());
            warnings.addAll(step.warnings());

            if (edge.sourceSurveyId() != null && !STATUS_UNKNOWN.equalsIgnoreCase(edge.accessibilityStatus())) {
                verifiedEdges++;
            }

            StringBuilder instruction = new StringBuilder();
            instruction.append(String.format(Locale.ROOT, "Proceed %.1f m", edge.distanceMeters()));
            if (edge.surfaceCondition() != null && !edge.surfaceCondition().isBlank()) {
                instruction.append(" along ").append(edge.surfaceCondition().strip());
            }
            instruction.append(" to node ").append(targetNode.nodeId());
            instruction.append(formatLandmarkSuffix(targetNode));
            instruction.append(formatNodeCues(targetNode, prefs));
            if (STATUS_UNKNOWN.equalsIgnoreCase(edge.accessibilityStatus())) {
                instruction.append(" [accessibility unverified]");
            } else if (STATUS_PARTIAL.equalsIgnoreCase(edge.accessibilityStatus())) {
                instruction.append(" [partial accessibility]");
            }
            instruction.append('.');
            directions.add(instruction.toString());
        }

        String verificationStatus;
        if (verifiedEdges == reversedSteps.size()) {
            verificationStatus = "VERIFIED";
        } else if (verifiedEdges > 0) {
            verificationStatus = "PARTIALLY_VERIFIED";
        } else {
            verificationStatus = "UNVERIFIED";
        }

        return new RouteResult(
                true,
                Math.round(totalDistance * 100.0) / 100.0,
                reversedNodeIds,
                edgeIds,
                coordinates,
                directions,
                List.copyOf(warnings),
                verificationStatus,
                "Route calculated successfully.");
    }

    private EdgeEvaluation evaluateEdge(
            RouteEdge edge,
            RoutePreferences prefs,
            Set<Long> blockedNodes,
            Set<Long> blockedEdges) {
        if (edge.blocked() || blockedEdges.contains(edge.edgeId())
                || blockedNodes.contains(edge.fromNodeId())
                || blockedNodes.contains(edge.toNodeId())) {
            return EdgeEvaluation.excluded("Blocked or impassable segment excluded.");
        }

        String status = edge.accessibilityStatus().toUpperCase(Locale.ROOT);
        if (STATUS_UNAVAILABLE.equals(status) || STATUS_INACCESSIBLE.equals(status)) {
            return EdgeEvaluation.excluded("Unavailable or inaccessible segment excluded.");
        }

        List<String> stepWarnings = new ArrayList<>();
        if (STATUS_UNKNOWN.equals(status)) {
            if (prefs.avoidUnknown()) {
                return EdgeEvaluation.excluded("Segment with UNKNOWN accessibility excluded by avoid-unknown preference.");
            }
            stepWarnings.add(String.format(
                    Locale.ROOT,
                    "Segment %d has UNKNOWN accessibility status (unverified).",
                    edge.edgeId()));
        } else if (STATUS_PARTIAL.equals(status)) {
            stepWarnings.add(String.format(
                    Locale.ROOT,
                    "Segment %d has PARTIAL accessibility; exercise caution.",
                    edge.edgeId()));
        }

        if (prefs.stepFree()) {
            if (Boolean.TRUE.equals(edge.hasStairs())) {
                return EdgeEvaluation.excluded("Stairs segment excluded by step-free preference.");
            }
            if (edge.hasStairs() == null) {
                if (prefs.avoidUnknown()) {
                    return EdgeEvaluation.excluded("Segment with unverified step-free status excluded by avoid-unknown preference.");
                }
                stepWarnings.add(String.format(
                        Locale.ROOT,
                        "Segment %d has unverified stair/step-free status.",
                        edge.edgeId()));
            }
        }

        if (prefs.minWidthCm() != null) {
            if (edge.widthCm() == null) {
                if (prefs.avoidUnknown()) {
                    return EdgeEvaluation.excluded("Segment with unverified width excluded by avoid-unknown preference.");
                }
                stepWarnings.add(String.format(
                        Locale.ROOT,
                        "Segment %d has unverified pathway width.",
                        edge.edgeId()));
            } else if (edge.widthCm() < prefs.minWidthCm()) {
                return EdgeEvaluation.excluded("Narrow segment excluded by minimum width preference.");
            }
        }

        if (prefs.maxSlopePercent() != null) {
            if (edge.slopePercent() == null) {
                if (prefs.avoidUnknown()) {
                    return EdgeEvaluation.excluded("Segment with unverified slope excluded by avoid-unknown preference.");
                }
                stepWarnings.add(String.format(
                        Locale.ROOT,
                        "Segment %d has unverified pathway slope.",
                        edge.edgeId()));
            } else if (edge.slopePercent() > prefs.maxSlopePercent()) {
                return EdgeEvaluation.excluded("Steep segment excluded by maximum slope preference.");
            }
        }

        if (Boolean.TRUE.equals(edge.hasOverheadObstacle())) {
            stepWarnings.add(String.format(
                    Locale.ROOT,
                    "Overhead obstacle reported on segment %d.",
                    edge.edgeId()));
        }
        if (Boolean.TRUE.equals(edge.hasOpenDrain())) {
            stepWarnings.add(String.format(
                    Locale.ROOT,
                    "Open drain hazard reported on segment %d.",
                    edge.edgeId()));
        }
        if (Boolean.TRUE.equals(edge.hasOpenManhole())) {
            stepWarnings.add(String.format(
                    Locale.ROOT,
                    "Open manhole hazard reported on segment %d.",
                    edge.edgeId()));
        }

        return EdgeEvaluation.usable(stepWarnings);
    }

    private static String formatLandmarkSuffix(RouteNode node) {
        if (node.landmarkDescription() != null && !node.landmarkDescription().isBlank()) {
            return " (" + node.landmarkDescription().strip() + ")";
        }
        if (node.nodeType() != null && !node.nodeType().isBlank()) {
            return " (" + node.nodeType().strip() + ")";
        }
        return "";
    }

    private static String formatNodeCues(RouteNode node, RoutePreferences prefs) {
        List<String> cues = new ArrayList<>();
        if (Boolean.TRUE.equals(node.hasAudibleSignal())) {
            cues.add("audible crossing signal");
        } else if (prefs.audibleGuidance() && node.hasAudibleSignal() == null) {
            cues.add("audible signal unverified");
        }
        if (Boolean.TRUE.equals(node.hasTrafficSignal())) {
            cues.add("traffic signal");
        }
        if (Boolean.TRUE.equals(node.hasTactileWarning())) {
            cues.add("tactile warning paving");
        } else if (prefs.tactileGuidance() && node.hasTactileWarning() == null) {
            cues.add("tactile paving unverified");
        }
        return cues.isEmpty() ? "" : " [" + String.join(", ", cues) + "]";
    }

    private static RouteResult noRoute(String message, List<String> warnings) {
        return new RouteResult(
                false,
                0.0,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                warnings,
                "NO_ROUTE",
                message);
    }

    private record DirectedStep(long targetNodeId, RouteEdge edge, List<String> warnings) {
    }

    private record Predecessor(long previousNodeId, DirectedStep step) {
    }

    private record NodeDistance(long nodeId, double distance) {
    }

    private record EdgeEvaluation(boolean usable, String reason, List<String> warnings) {
        static EdgeEvaluation usable(List<String> warnings) {
            return new EdgeEvaluation(true, null, warnings);
        }

        static EdgeEvaluation excluded(String reason) {
            return new EdgeEvaluation(false, reason, List.of());
        }
    }
}
