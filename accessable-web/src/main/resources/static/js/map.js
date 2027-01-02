/**
 * Leaflet map controller for the Thakur Village, Kandivali East pilot area.
 * Handles place markers, published barrier markers, calculated route rendering,
 * pilot bounding box display, and interactive coordinate picking.
 */
(function (global) {
    'use strict';

    function parseValidCoordValue(value) {
        if (value === null || value === undefined || typeof value === 'boolean') {
            return null;
        }
        if (typeof value === 'string' && value.trim() === '') {
            return null;
        }
        const num = Number(value);
        return Number.isFinite(num) ? num : null;
    }

    function isValidCoordinate(latitude, longitude) {
        const lat = parseValidCoordValue(latitude);
        const lng = parseValidCoordValue(longitude);
        return lat !== null && lng !== null && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
    }

    function createPopupElement(titleText, lines, actionLabel, onAction) {
        const container = document.createElement('div');
        container.className = 'map-popup';

        const title = document.createElement('strong');
        title.className = 'map-popup-title';
        title.textContent = titleText;
        container.appendChild(title);

        (lines || []).forEach(function (line) {
            if (!line) {
                return;
            }
            const p = document.createElement('div');
            p.className = 'map-popup-line';
            p.textContent = line;
            container.appendChild(p);
        });

        if (actionLabel && typeof onAction === 'function') {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = 'btn btn-sm btn-primary map-popup-btn';
            btn.textContent = actionLabel;
            btn.setAttribute('aria-label', actionLabel + ' for ' + titleText);
            btn.addEventListener('click', onAction);
            container.appendChild(btn);
        }

        return container;
    }

    function AccessMap(elementId, handlers) {
        this.elementId = elementId;
        this.handlers = handlers || {};
        this.map = null;
        this.placesLayer = null;
        this.barriersLayer = null;
        this.routeLayer = null;
        this.pickLayer = null;
        this.pilotBoundsLayer = null;
        this.placeMarkersById = new Map();
        this.pickCallback = null;
        this.pickModeLabel = '';
    }

    AccessMap.prototype.init = function () {
        if (typeof global.L === 'undefined') {
            throw new Error('Leaflet library failed to load. Check internet connectivity or CDN access.');
        }

        const cfg = global.APP_CONFIG;
        const center = [cfg.PILOT_CENTER.latitude, cfg.PILOT_CENTER.longitude];

        this.map = global.L.map(this.elementId, {
            center: center,
            zoom: cfg.PILOT_CENTER.zoom,
            minZoom: 13,
            maxZoom: 19
        });

        global.L.tileLayer(cfg.TILE_LAYER_URL, {
            attribution: cfg.TILE_LAYER_ATTRIBUTION,
            maxZoom: 19
        }).addTo(this.map);

        global.L.control.scale({ imperial: false }).addTo(this.map);

        // Show pilot bounding box (South, West) to (North, East)
        const bounds = [
            [cfg.PILOT_BOUNDS.south, cfg.PILOT_BOUNDS.west],
            [cfg.PILOT_BOUNDS.north, cfg.PILOT_BOUNDS.east]
        ];
        this.pilotBoundsLayer = global.L.rectangle(bounds, {
            color: '#0b6e69',
            weight: 1.5,
            dashArray: '6 4',
            fillOpacity: 0.03,
            interactive: false
        }).addTo(this.map);

        // Pilot area reference marker
        const refMarker = global.L.marker(center, {
            title: 'Thakur Village pilot reference point'
        }).addTo(this.map);
        refMarker.bindPopup(
            createPopupElement(
                'Thakur Village Pilot Area',
                [
                    'Kandivali East, Mumbai',
                    'Center: ' + cfg.PILOT_CENTER.latitude.toFixed(6) + ', ' + cfg.PILOT_CENTER.longitude.toFixed(6),
                    'Base map shows geographic context only; accessibility requires verified surveys.'
                ]
            )
        );

        this.placesLayer = global.L.layerGroup().addTo(this.map);
        this.barriersLayer = global.L.layerGroup().addTo(this.map);
        this.routeLayer = global.L.layerGroup().addTo(this.map);
        this.pickLayer = global.L.layerGroup().addTo(this.map);

        const self = this;
        this.map.on('click', function (event) {
            if (typeof self.pickCallback === 'function') {
                const lat = Number(event.latlng.lat.toFixed(7));
                const lng = Number(event.latlng.lng.toFixed(7));
                const cb = self.pickCallback;
                self.clearPickMode();
                cb({ latitude: lat, longitude: lng });
            }
        });

        return this;
    };

    AccessMap.prototype.resetView = function () {
        if (!this.map) {
            return;
        }
        const cfg = global.APP_CONFIG;
        this.map.setView([cfg.PILOT_CENTER.latitude, cfg.PILOT_CENTER.longitude], cfg.PILOT_CENTER.zoom);
    };

    AccessMap.prototype.invalidateSize = function () {
        if (this.map) {
            this.map.invalidateSize();
        }
    };

    AccessMap.prototype.setPickMode = function (label, callback) {
        this.pickModeLabel = label || 'Pick coordinates';
        this.pickCallback = callback;
        const el = document.getElementById(this.elementId);
        if (el) {
            el.classList.add('map-pick-active');
        }
    };

    AccessMap.prototype.clearPickMode = function () {
        this.pickCallback = null;
        this.pickModeLabel = '';
        const el = document.getElementById(this.elementId);
        if (el) {
            el.classList.remove('map-pick-active');
        }
        if (typeof this.handlers.onPickModeCleared === 'function') {
            this.handlers.onPickModeCleared();
        }
    };

    AccessMap.prototype.showPickedPin = function (latitude, longitude, label) {
        if (!this.pickLayer) {
            return;
        }
        this.pickLayer.clearLayers();
        if (!isValidCoordinate(latitude, longitude)) {
            return;
        }
        const lat = Number(latitude);
        const lng = Number(longitude);
        const marker = global.L.circleMarker([lat, lng], {
            radius: 7,
            color: '#1d4ed8',
            weight: 2,
            fillColor: '#60a5fa',
            fillOpacity: 0.9
        });
        marker.bindTooltip(label || 'Selected coordinate');
        marker.addTo(this.pickLayer);
    };

    AccessMap.prototype.renderPlaces = function (places, selectedPlaceId) {
        if (!this.placesLayer) {
            return;
        }
        this.placesLayer.clearLayers();
        this.placeMarkersById.clear();

        if (!Array.isArray(places) || places.length === 0) {
            return;
        }

        const cfg = global.APP_CONFIG;
        const self = this;

        places.forEach(function (place) {
            if (!place || !isValidCoordinate(place.latitude, place.longitude)) {
                return;
            }
            const lat = Number(place.latitude);
            const lng = Number(place.longitude);
            const statusKey = String(place.accessibilityStatus || 'UNKNOWN').toUpperCase();
            const statusMeta = cfg.ACCESSIBILITY_STATUSES[statusKey] || cfg.ACCESSIBILITY_STATUSES.UNKNOWN;
            const isSelected = selectedPlaceId != null && Number(selectedPlaceId) === Number(place.id);

            const marker = global.L.circleMarker([lat, lng], {
                radius: isSelected ? 11 : 8,
                color: isSelected ? '#0f172a' : statusMeta.color,
                weight: isSelected ? 3 : 2,
                fillColor: statusMeta.fillColor,
                fillOpacity: 0.88
            });

            const popupEl = createPopupElement(
                place.name || ('Place #' + place.id),
                [
                    'Category: ' + (place.category || 'Unspecified'),
                    'Status: ' + statusMeta.label,
                    'Coordinates: ' + lat.toFixed(6) + ', ' + lng.toFixed(6)
                ],
                'View Details',
                function () {
                    if (typeof self.handlers.onPlaceDetailsRequested === 'function') {
                        self.handlers.onPlaceDetailsRequested(place);
                    } else if (typeof self.handlers.onPlaceSelected === 'function') {
                        self.handlers.onPlaceSelected(place);
                    }
                }
            );

            marker.bindPopup(popupEl);
            marker.bindTooltip((place.name || 'Place') + ' (' + statusMeta.shortLabel + ')');
            marker.on('click', function () {
                if (typeof self.handlers.onPlaceSelected === 'function') {
                    self.handlers.onPlaceSelected(place);
                }
            });

            marker.addTo(self.placesLayer);
            self.placeMarkersById.set(Number(place.id), marker);
        });
    };

    AccessMap.prototype.focusPlace = function (place) {
        if (!this.map || !place || !isValidCoordinate(place.latitude, place.longitude)) {
            return;
        }
        this.map.setView([Number(place.latitude), Number(place.longitude)], Math.max(this.map.getZoom(), 17), {
            animate: true
        });
        const marker = this.placeMarkersById.get(Number(place.id));
        if (marker) {
            marker.openPopup();
        }
    };

    AccessMap.prototype.renderBarriers = function (barriers, visible) {
        if (!this.barriersLayer) {
            return;
        }
        this.barriersLayer.clearLayers();
        if (visible === false || !Array.isArray(barriers) || barriers.length === 0) {
            return;
        }

        barriers.forEach(function (barrier) {
            if (!barrier || !isValidCoordinate(barrier.latitude, barrier.longitude)) {
                return;
            }
            const lat = Number(barrier.latitude);
            const lng = Number(barrier.longitude);
            const marker = global.L.circleMarker([lat, lng], {
                radius: 7,
                color: '#7f1d1d',
                weight: 2,
                fillColor: '#f97316',
                fillOpacity: 0.92
            });

            marker.bindPopup(
                createPopupElement(
                    'Barrier: ' + (barrier.barrierType || 'Reported Hazard'),
                    [
                        barrier.description || '',
                        'Status: ' + (barrier.status || 'APPROVED'),
                        'Coordinates: ' + lat.toFixed(6) + ', ' + lng.toFixed(6)
                    ]
                )
            );
            marker.bindTooltip('Barrier: ' + (barrier.barrierType || 'Hazard'));
            marker.addTo(this.barriersLayer);
        }, this);
    };

    AccessMap.prototype.renderRoute = function (routeResult) {
        if (!this.routeLayer) {
            return;
        }
        this.routeLayer.clearLayers();

        if (!routeResult || routeResult.routeFound !== true || !Array.isArray(routeResult.coordinates) || routeResult.coordinates.length === 0) {
            return;
        }

        const latLngs = routeResult.coordinates
            .filter(function (c) {
                return c && isValidCoordinate(c.latitude, c.longitude);
            })
            .map(function (c) {
                return [Number(c.latitude), Number(c.longitude)];
            });

        if (latLngs.length === 0) {
            return;
        }

        const color = routeResult.verificationStatus === 'VERIFIED'
            ? '#0f766e'
            : (routeResult.verificationStatus === 'PARTIALLY_VERIFIED' ? '#d97706' : '#2563eb');

        const polyline = global.L.polyline(latLngs, {
            color: color,
            weight: 6,
            opacity: 0.9,
            dashArray: routeResult.verificationStatus === 'UNVERIFIED' ? '8 6' : null
        }).addTo(this.routeLayer);

        const startPt = latLngs[0];
        const endPt = latLngs[latLngs.length - 1];

        global.L.circleMarker(startPt, {
            radius: 8,
            color: '#064e3b',
            weight: 3,
            fillColor: '#10b981',
            fillOpacity: 1
        }).bindTooltip('Route Start').addTo(this.routeLayer);

        global.L.circleMarker(endPt, {
            radius: 8,
            color: '#7c2d12',
            weight: 3,
            fillColor: '#f59e0b',
            fillOpacity: 1
        }).bindTooltip('Route Destination').addTo(this.routeLayer);

        if (latLngs.length > 1) {
            this.map.fitBounds(polyline.getBounds(), { padding: [36, 36], maxZoom: 18 });
        } else {
            this.map.setView(startPt, 17);
        }
    };

    AccessMap.prototype.clearRoute = function () {
        if (this.routeLayer) {
            this.routeLayer.clearLayers();
        }
    };

    global.AccessMap = AccessMap;
})(window);
