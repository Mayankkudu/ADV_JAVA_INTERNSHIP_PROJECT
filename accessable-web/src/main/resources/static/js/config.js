/**
 * Central configuration for the AccessAble Mumbai frontend.
 * Pilot area: Thakur Village, Kandivali East, Mumbai.
 */
(function (global) {
    'use strict';

    const PILOT_CENTER = Object.freeze({
        latitude: 19.2059442,
        longitude: 72.8745916,
        zoom: 16
    });

    // Bounding box in Leaflet/Overpass canonical values (South, West, North, East)
    const PILOT_BOUNDS = Object.freeze({
        south: 19.200000,
        west: 72.868000,
        north: 19.213000,
        east: 72.881000
    });

    /**
     * Five-state accessibility classification matching backend AccessibilityStatus enum.
     * UNKNOWN is kept strictly distinct from UNAVAILABLE and INACCESSIBLE.
     */
    const ACCESSIBILITY_STATUSES = Object.freeze({
        ACCESSIBLE: {
            code: 'ACCESSIBLE',
            label: 'Accessible',
            shortLabel: 'Accessible',
            color: '#0f766e',
            fillColor: '#14b8a6',
            badgeClass: 'status-accessible',
            description: 'Verified accessible based on reviewed backend data.'
        },
        PARTIAL: {
            code: 'PARTIAL',
            label: 'Partially Accessible',
            shortLabel: 'Partial',
            color: '#b45309',
            fillColor: '#f59e0b',
            badgeClass: 'status-partial',
            description: 'Some barriers or limitations exist; review details carefully.'
        },
        INACCESSIBLE: {
            code: 'INACCESSIBLE',
            label: 'Inaccessible',
            shortLabel: 'Inaccessible',
            color: '#b91c1c',
            fillColor: '#ef4444',
            badgeClass: 'status-inaccessible',
            description: 'Significant barriers prevent accessible entry or passage.'
        },
        UNKNOWN: {
            code: 'UNKNOWN',
            label: 'Unknown (Unverified)',
            shortLabel: 'Unknown',
            color: '#475569',
            fillColor: '#94a3b8',
            badgeClass: 'status-unknown',
            description: 'Accessibility information is currently unavailable or unverified.'
        },
        UNAVAILABLE: {
            code: 'UNAVAILABLE',
            label: 'Unavailable',
            shortLabel: 'Unavailable',
            color: '#6b21a8',
            fillColor: '#a855f7',
            badgeClass: 'status-unavailable',
            description: 'Accessibility information or facility access is currently unavailable.'
        }
    });

    const ROUTE_VERIFICATION_STATUSES = Object.freeze({
        VERIFIED: {
            code: 'VERIFIED',
            label: 'Verified Route',
            badgeClass: 'status-accessible',
            description: 'All segments along this route have approved survey data.'
        },
        PARTIALLY_VERIFIED: {
            code: 'PARTIALLY_VERIFIED',
            label: 'Partially Verified Route',
            badgeClass: 'status-partial',
            description: 'Some segments are verified; other segments remain unverified.'
        },
        UNVERIFIED: {
            code: 'UNVERIFIED',
            label: 'Unverified Route',
            badgeClass: 'status-unknown',
            description: 'Segments along this path do not yet have verified survey data.'
        },
        NO_ROUTE: {
            code: 'NO_ROUTE',
            label: 'No Route Found',
            badgeClass: 'status-inaccessible',
            description: 'No matching path could be computed with the current constraints.'
        }
    });

    const FACILITY_STATUSES = Object.freeze({
        YES: {
            code: 'YES',
            label: 'YES — Available',
            shortLabel: 'YES',
            badgeClass: 'status-accessible',
            description: 'Facility observed as present and available.'
        },
        NO: {
            code: 'NO',
            label: 'NO — Not Available',
            shortLabel: 'NO',
            badgeClass: 'status-inaccessible',
            description: 'Facility observed as absent or not provided.'
        },
        UNKNOWN: {
            code: 'UNKNOWN',
            label: 'UNKNOWN — Unverified',
            shortLabel: 'UNKNOWN',
            badgeClass: 'status-unknown',
            description: 'Facility status has not been verified yet.'
        },
        PARTIAL: {
            code: 'PARTIAL',
            label: 'PARTIAL — Partially Available',
            shortLabel: 'PARTIAL',
            badgeClass: 'status-partial',
            description: 'Facility is present with limitations; inspect details.'
        },
        UNAVAILABLE: {
            code: 'UNAVAILABLE',
            label: 'UNAVAILABLE — Out of Service',
            shortLabel: 'UNAVAILABLE',
            badgeClass: 'status-unavailable',
            description: 'Facility exists or was recorded as currently unavailable.'
        }
    });

    const DEFAULT_PREFERENCES = Object.freeze({
        stepFree: true,
        avoidUnknown: false,
        minWidthCm: null,
        maxSlopePercent: null,
        voiceAssistance: false,
        tactileGuidance: false,
        audibleGuidance: false,
        highContrast: false,
        largeText: false,
        visualGuidance: false,
        vibrationGuidance: false
    });

    const COMMON_CATEGORIES = Object.freeze([
        'HOSPITAL',
        'CLINIC',
        'PHARMACY',
        'SCHOOL',
        'COLLEGE',
        'PARK',
        'PLAYGROUND',
        'RESTAURANT',
        'CAFE',
        'BANK',
        'ATM',
        'BUS_STATION',
        'RAILWAY_STATION',
        'PLACE_OF_WORSHIP',
        'SUPERMARKET',
        'PUBLIC_BUILDING'
    ]);

    const COMMON_BARRIER_TYPES = Object.freeze([
        'MISSING_RAMP',
        'BROKEN_FOOTPATH',
        'BLOCKED_SIDEWALK',
        'STAIRS_ONLY',
        'OPEN_DRAIN',
        'OPEN_MANHOLE',
        'OVERHEAD_OBSTACLE',
        'NARROW_PASSAGE',
        'STEEP_SLOPE',
        'NO_TACTILE_PAVING',
        'OTHER'
    ]);

    global.APP_CONFIG = Object.freeze({
        PROJECT_NAME: 'AccessAble Mumbai',
        TAGLINE: 'Explore Mumbai Without Barriers.',
        PILOT_AREA_NAME: 'Thakur Village, Kandivali East, Mumbai',
        PILOT_CENTER: PILOT_CENTER,
        PILOT_BOUNDS: PILOT_BOUNDS,
        ACCESSIBILITY_STATUSES: ACCESSIBILITY_STATUSES,
        ROUTE_VERIFICATION_STATUSES: ROUTE_VERIFICATION_STATUSES,
        FACILITY_STATUSES: FACILITY_STATUSES,
        DEFAULT_PREFERENCES: DEFAULT_PREFERENCES,
        COMMON_CATEGORIES: COMMON_CATEGORIES,
        COMMON_BARRIER_TYPES: COMMON_BARRIER_TYPES,
        TILE_LAYER_URL: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
        TILE_LAYER_ATTRIBUTION: '&copy; OpenStreetMap contributors'
    });
})(window);
