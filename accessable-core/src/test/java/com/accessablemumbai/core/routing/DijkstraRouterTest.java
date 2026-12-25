package com.accessablemumbai.core.routing;

import com.accessablemumbai.core.model.RouteEdge;
import com.accessablemumbai.core.model.RouteNode;
import com.accessablemumbai.core.model.RoutePreferences;
import com.accessablemumbai.core.model.RouteResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DijkstraRouterTest {

    private final DijkstraRouter router = new DijkstraRouter();

    @Test
    void findsShortestValidRouteWithCoordinatesDirectionsAndVerifiedStatus() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, "ENTRANCE", true, true, true, "Thakur Village Main Gate"),
                node(2, 19.2055, 72.8743, "CROSSING", true, true, true, "Signalized Crossing"),
                node(3, 19.2060, 72.8746, "WAYPOINT", null, null, null, "Garden Ramp"));

        List<RouteEdge> edges = List.of(
                edge(10, 1, 2, true, 40.0, 150.0, 2.0, false, "ACCESSIBLE", 101L),
                edge(11, 2, 3, true, 35.0, 140.0, 3.0, false, "ACCESSIBLE", 102L),
                edge(12, 1, 3, true, 120.0, 160.0, 1.0, false, "ACCESSIBLE", 103L));

        RouteResult result = router.calculateRoute(
                nodes, edges, 1, 3, new RoutePreferences(true, true, 120.0, 5.0, true, true));

        assertTrue(result.routeFound());
        assertEquals(75.0, result.totalDistanceMeters());
        assertEquals(List.of(1L, 2L, 3L), result.nodeIds());
        assertEquals(List.of(10L, 11L), result.edgeIds());
        assertEquals(3, result.coordinates().size());
        assertEquals(3, result.directions().size());
        assertTrue(result.directions().get(0).contains("Thakur Village Main Gate"));
        assertTrue(result.directions().get(1).contains("audible crossing signal"));
        assertEquals("VERIFIED", result.verificationStatus());
    }

    @Test
    void respectsOneWayEdges() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, null, null, null, null, null),
                node(2, 19.2055, 72.8745, null, null, null, null, null));

        // Only directed 1 -> 2 exists (bidirectional = false).
        List<RouteEdge> edges = List.of(
                edge(10, 1, 2, false, 50.0, 150.0, 2.0, false, "ACCESSIBLE", 1L));

        assertTrue(router.calculateRoute(nodes, edges, 1, 2, RoutePreferences.defaults()).routeFound());

        RouteResult reverse = router.calculateRoute(nodes, edges, 2, 1, RoutePreferences.defaults());
        assertFalse(reverse.routeFound());
        assertEquals("NO_ROUTE", reverse.verificationStatus());
    }

    @Test
    void avoidsStairsWhenStepFreePreferredAndFallsBackWhenNoAlternative() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, null, null, null, null, null),
                node(2, 19.2055, 72.8745, null, null, null, null, null),
                node(3, 19.2060, 72.8750, null, null, null, null, null));

        List<RouteEdge> edges = List.of(
                // Short direct edge has stairs.
                edge(10, 1, 3, true, 20.0, 150.0, 0.0, true, "PARTIAL", 1L),
                // Longer detour is step-free.
                edge(11, 1, 2, true, 30.0, 150.0, 2.0, false, "ACCESSIBLE", 2L),
                edge(12, 2, 3, true, 30.0, 150.0, 2.0, false, "ACCESSIBLE", 3L));

        RouteResult stepFree = router.calculateRoute(
                nodes, edges, 1, 3, new RoutePreferences(true, false, null, null, false, false));
        assertTrue(stepFree.routeFound());
        assertEquals(60.0, stepFree.totalDistanceMeters());
        assertEquals(List.of(11L, 12L), stepFree.edgeIds());

        // If only stairs edge exists and stepFree is true, returns NO_ROUTE.
        RouteResult stairsOnly = router.calculateRoute(
                nodes, List.of(edges.get(0)), 1, 3, new RoutePreferences(true, false, null, null, false, false));
        assertFalse(stairsOnly.routeFound());
        assertTrue(stairsOnly.warnings().stream().anyMatch(w -> w.contains("Stairs")));
    }

    @Test
    void enforcesMinimumWidthAndMaximumSlopeConstraints() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, null, null, null, null, null),
                node(2, 19.2055, 72.8745, null, null, null, null, null));

        RouteEdge narrow = edge(10, 1, 2, true, 25.0, 75.0, 2.0, false, "ACCESSIBLE", 1L);
        RouteEdge steep = edge(11, 1, 2, true, 30.0, 150.0, 12.5, false, "ACCESSIBLE", 2L);
        RouteEdge compliant = edge(12, 1, 2, true, 45.0, 130.0, 5.0, false, "ACCESSIBLE", 3L);

        RoutePreferences prefs = new RoutePreferences(true, true, 100.0, 8.0, false, false);
        RouteResult result = router.calculateRoute(nodes, List.of(narrow, steep, compliant), 1, 2, prefs);

        assertTrue(result.routeFound());
        assertEquals(List.of(12L), result.edgeIds());
        assertEquals(45.0, result.totalDistanceMeters());

        RouteResult noRoute = router.calculateRoute(nodes, List.of(narrow, steep), 1, 2, prefs);
        assertFalse(noRoute.routeFound());
        assertTrue(noRoute.warnings().stream().anyMatch(w -> w.contains("width")));
        assertTrue(noRoute.warnings().stream().anyMatch(w -> w.contains("slope")));
    }

    @Test
    void unknownIsAllowedWithWarningUnlessAvoidUnknownIsTrue() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, null, null, null, null, null),
                node(2, 19.2055, 72.8745, null, null, null, null, null));

        RouteEdge unknownEdge = new RouteEdge(
                10, 1, 2, true, 40.0, null, null, null, null, null, null, null, null, false, "UNKNOWN", null);

        // UNKNOWN is NOT UNAVAILABLE when avoidUnknown = false.
        RouteResult allowed = router.calculateRoute(
                nodes, List.of(unknownEdge), 1, 2, new RoutePreferences(true, false, 90.0, 8.0, false, false));
        assertTrue(allowed.routeFound());
        assertEquals("UNVERIFIED", allowed.verificationStatus());
        assertTrue(allowed.warnings().stream().anyMatch(w -> w.contains("UNKNOWN")));

        // Excluded when avoidUnknown = true.
        RouteResult excluded = router.calculateRoute(
                nodes, List.of(unknownEdge), 1, 2, new RoutePreferences(true, true, 90.0, 8.0, false, false));
        assertFalse(excluded.routeFound());
        assertEquals("NO_ROUTE", excluded.verificationStatus());
    }

    @Test
    void excludesBlockedEdgesAndApprovedBarriers() {
        List<RouteNode> nodes = List.of(
                node(1, 19.2050, 72.8740, null, null, null, null, null),
                node(2, 19.2055, 72.8745, null, null, null, null, null));
        RouteEdge edge = edge(10, 1, 2, true, 40.0, 150.0, 2.0, false, "ACCESSIBLE", 1L);

        RouteResult blockedByBarrier = router.calculateRoute(
                nodes, List.of(edge), 1, 2, RoutePreferences.defaults(), Set.of(), Set.of(10L));
        assertFalse(blockedByBarrier.routeFound());
    }

    private static RouteNode node(
            long id,
            double lat,
            double lon,
            String type,
            Boolean audible,
            Boolean traffic,
            Boolean tactile,
            String landmark) {
        return new RouteNode(id, lat, lon, type, audible, traffic, tactile, landmark);
    }

    private static RouteEdge edge(
            long id,
            long from,
            long to,
            boolean bidirectional,
            double distance,
            Double widthCm,
            Double slopePercent,
            Boolean hasStairs,
            String status,
            Long sourceSurveyId) {
        return new RouteEdge(
                id, from, to, bidirectional, distance, widthCm, slopePercent, hasStairs,
                null, null, null, null, "paved", false, status, sourceSurveyId);
    }
}
