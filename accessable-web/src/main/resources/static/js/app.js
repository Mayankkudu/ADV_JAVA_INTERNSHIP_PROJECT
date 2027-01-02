/**
 * Main application controller for AccessAble Mumbai.
 * Coordinates tabs, authentication state, backend API calls, Leaflet map,
 * accessibility preferences, barrier reporting, volunteer surveys, and admin review.
 */
(function (global) {
    'use strict';

    const cfg = global.APP_CONFIG;
    const api = global.ApiClient;

    const state = {
        user: null,
        places: [],
        allPlacesForSelect: [],
        selectedPlace: null,
        placesRequestId: 0,
        placesAbortController: null,
        placesDebounceTimer: null,
        facilityRequestId: 0,
        facilitiesAbortController: null,
        barriers: [],
        preferences: Object.assign({}, cfg.DEFAULT_PREFERENCES),
        lastRoute: null,
        isSpeaking: false,
        activeTab: 'places',
        lastPickTriggerBtn: null,
        mapInstance: null
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function setHidden(el, hidden) {
        if (!el) {
            return;
        }
        el.classList.toggle('hidden', Boolean(hidden));
    }

    function clearChildren(el) {
        if (!el) {
            return;
        }
        while (el.firstChild) {
            el.removeChild(el.firstChild);
        }
    }

    function showFeedback(el, type, message, fields) {
        if (!el) {
            return;
        }
        clearChildren(el);
        el.className = 'feedback-box ' + (type || 'info');
        el.setAttribute('role', (type === 'error' || type === 'warning') ? 'alert' : 'status');

        const msgSpan = document.createElement('div');
        msgSpan.textContent = message;
        el.appendChild(msgSpan);

        if (fields && typeof fields === 'object') {
            const keys = Object.keys(fields);
            if (keys.length > 0) {
                const ul = document.createElement('ul');
                ul.className = 'field-errors';
                keys.forEach(function (field) {
                    const li = document.createElement('li');
                    li.textContent = field + ': ' + fields[field];
                    ul.appendChild(li);
                });
                el.appendChild(ul);
            }
        }
        setHidden(el, false);
    }

    function hideFeedback(el) {
        if (!el) {
            return;
        }
        clearChildren(el);
        setHidden(el, true);
    }

    function showGlobalBanner(type, message) {
        const banner = byId('global-banner');
        const textEl = byId('global-banner-text');
        if (!banner || !textEl) {
            return;
        }
        banner.className = 'global-banner ' + (type || 'info');
        textEl.textContent = message;
        setHidden(banner, false);
    }

    function statusMeta(status) {
        const key = String(status || 'UNKNOWN').toUpperCase();
        return cfg.ACCESSIBILITY_STATUSES[key] || cfg.ACCESSIBILITY_STATUSES.UNKNOWN;
    }

    function facilityStatusMeta(status) {
        const key = String(status || 'UNKNOWN').toUpperCase();
        return (cfg.FACILITY_STATUSES && cfg.FACILITY_STATUSES[key]) || {
            code: key,
            label: key,
            shortLabel: key,
            badgeClass: 'status-unknown'
        };
    }

    function setButtonBusy(btn, busy, busyLabel) {
        if (!btn) {
            return;
        }
        if (busy) {
            if (!btn.dataset.originalLabel) {
                btn.dataset.originalLabel = btn.textContent;
            }
            btn.disabled = true;
            if (busyLabel) {
                btn.textContent = busyLabel;
            }
        } else {
            btn.disabled = false;
            if (btn.dataset.originalLabel) {
                btn.textContent = btn.dataset.originalLabel;
            }
        }
    }

    function formatCoords(lat, lng, decimals) {
        const latNum = Number(lat);
        const lngNum = Number(lng);
        if (lat === null || lat === undefined || lng === null || lng === undefined ||
            String(lat).trim() === '' || String(lng).trim() === '' ||
            !Number.isFinite(latNum) || !Number.isFinite(lngNum)) {
            return 'Invalid coordinates';
        }
        return latNum.toFixed(decimals) + ', ' + lngNum.toFixed(decimals);
    }

    function parseCoordinatePair(rawLat, rawLng, label) {
        const latStr = String(rawLat == null ? '' : rawLat).trim();
        const lngStr = String(rawLng == null ? '' : rawLng).trim();
        if (latStr === '' || lngStr === '') {
            throw new Error('Please enter or pick both ' + label + ' latitude and longitude.');
        }
        const lat = Number(latStr);
        const lng = Number(lngStr);
        if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
            throw new Error('Please enter numeric ' + label + ' coordinates.');
        }
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new Error(label + ' coordinates must be within latitude -90..90 and longitude -180..180.');
        }
        return { latitude: lat, longitude: lng };
    }

    function formatObservedTimestamp(value) {
        if (!value) {
            return '';
        }
        const parsed = new Date(value);
        if (Number.isNaN(parsed.getTime())) {
            return String(value);
        }
        return parsed.toLocaleString(undefined, {
            year: 'numeric',
            month: 'short',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit',
            timeZoneName: 'short'
        });
    }

    function reviewBadgeClass(status) {
        const key = String(status || 'PENDING').toUpperCase();
        if (key === 'APPROVED') {
            return 'status-approved';
        }
        if (key === 'REJECTED') {
            return 'status-rejected';
        }
        return 'status-pending';
    }

    function formatError(err, fallback) {
        if (err && err.name === 'ApiError') {
            return { message: err.message, fields: err.fields, status: err.status };
        }
        return { message: (err && err.message) || fallback || 'Unexpected error.', fields: null, status: 0 };
    }

    function populateDatalists() {
        const catList = byId('place-category-options');
        if (catList) {
            clearChildren(catList);
            const seenByLower = new Map();
            cfg.COMMON_CATEGORIES.forEach(function (cat) {
                seenByLower.set(cat.toLowerCase(), cat);
            });
            state.allPlacesForSelect.forEach(function (p) {
                if (p.category) {
                    seenByLower.set(String(p.category).toLowerCase(), String(p.category));
                }
            });
            Array.from(seenByLower.values()).sort().forEach(function (cat) {
                const opt = document.createElement('option');
                opt.value = cat;
                catList.appendChild(opt);
            });
        }

        const barrierList = byId('barrier-type-options');
        if (barrierList && barrierList.childElementCount === 0) {
            cfg.COMMON_BARRIER_TYPES.forEach(function (bt) {
                const opt = document.createElement('option');
                opt.value = bt;
                barrierList.appendChild(opt);
            });
        }
    }

    function applyDisplayPreferences() {
        document.body.classList.toggle('high-contrast', Boolean(state.preferences.highContrast));
        document.documentElement.classList.toggle('large-text', Boolean(state.preferences.largeText));

        const contrastBtn = byId('toggle-contrast-btn');
        if (contrastBtn) {
            contrastBtn.setAttribute('aria-pressed', String(Boolean(state.preferences.highContrast)));
        }
        const largeTextBtn = byId('toggle-large-text-btn');
        if (largeTextBtn) {
            largeTextBtn.setAttribute('aria-pressed', String(Boolean(state.preferences.largeText)));
        }
    }

    function syncPreferencesForm() {
        byId('pref-step-free').checked = Boolean(state.preferences.stepFree);
        byId('pref-avoid-unknown').checked = Boolean(state.preferences.avoidUnknown);
        byId('pref-min-width').value = state.preferences.minWidthCm != null ? state.preferences.minWidthCm : '';
        byId('pref-max-slope').value = state.preferences.maxSlopePercent != null ? state.preferences.maxSlopePercent : '';
        byId('pref-voice').checked = Boolean(state.preferences.voiceAssistance);
        byId('pref-tactile').checked = Boolean(state.preferences.tactileGuidance);
        byId('pref-audible').checked = Boolean(state.preferences.audibleGuidance);
        byId('pref-high-contrast').checked = Boolean(state.preferences.highContrast);
        byId('pref-large-text').checked = Boolean(state.preferences.largeText);
        byId('pref-visual').checked = Boolean(state.preferences.visualGuidance);
        byId('pref-vibration').checked = Boolean(state.preferences.vibrationGuidance);
    }

    function applyPreferencesToRouteForm() {
        byId('route-step-free').checked = Boolean(state.preferences.stepFree);
        byId('route-avoid-unknown').checked = Boolean(state.preferences.avoidUnknown);
        byId('route-tactile').checked = Boolean(state.preferences.tactileGuidance);
        byId('route-audible').checked = Boolean(state.preferences.audibleGuidance);
        byId('route-min-width').value = state.preferences.minWidthCm != null ? state.preferences.minWidthCm : '';
        byId('route-max-slope').value = state.preferences.maxSlopePercent != null ? state.preferences.maxSlopePercent : '';
    }

    function switchTab(tabName) {
        state.activeTab = tabName;
        document.querySelectorAll('.tab-btn').forEach(function (btn) {
            const isSelected = btn.getAttribute('data-tab') === tabName;
            btn.setAttribute('aria-selected', String(isSelected));
            btn.setAttribute('tabindex', isSelected ? '0' : '-1');
        });
        document.querySelectorAll('.tab-panel').forEach(function (panel) {
            setHidden(panel, panel.id !== 'panel-' + tabName);
        });
    }

    function updateAuthUI() {
        const pill = byId('auth-status-pill');
        const signedInCard = byId('account-signed-in');
        const guestForms = byId('account-guest-forms');
        const profileText = byId('account-profile-text');
        const barrierNotice = byId('barrier-auth-notice');
        const barrierForm = byId('barrier-form');
        const prefsNotice = byId('prefs-mode-notice');
        const prefsSaveBtn = byId('prefs-save-btn');
        const surveysTabBtn = byId('tab-btn-surveys');
        const adminTabBtn = byId('tab-btn-admin');
        const selectedSurveyBtn = byId('selected-survey-btn');

        const user = state.user;
        const role = user && user.role ? String(user.role).toUpperCase() : null;
        const isVolunteerOrAdmin = role === 'VOLUNTEER' || role === 'ADMIN';
        const isAdmin = role === 'ADMIN';

        if (user) {
            pill.textContent = user.name + ' (' + role + ')';
            pill.className = 'header-pill ok';
            profileText.textContent = 'Signed in as ' + user.name + ' (' + user.email + ') — Role: ' + role + ', User ID: ' + user.userId;
            setHidden(signedInCard, false);
            setHidden(guestForms, true);
            setHidden(barrierNotice, true);
            setHidden(barrierForm, false);
            prefsNotice.textContent = 'Signed in: preferences load from and save to your account.';
            prefsSaveBtn.textContent = 'Save Preferences to Account';
        } else {
            pill.textContent = 'Guest';
            pill.className = 'header-pill';
            setHidden(signedInCard, true);
            setHidden(guestForms, false);
            setHidden(barrierNotice, false);
            setHidden(barrierForm, true);
            prefsNotice.textContent = 'Sign in to save preferences to your account. As a guest, display toggles apply to this browser session.';
            prefsSaveBtn.textContent = 'Apply Preferences for This Session';
        }

        setHidden(surveysTabBtn, !isVolunteerOrAdmin);
        setHidden(adminTabBtn, !isAdmin);
        setHidden(selectedSurveyBtn, !isVolunteerOrAdmin);

        if (!isVolunteerOrAdmin && state.activeTab === 'surveys') {
            switchTab('places');
            if (byId('tab-btn-places')) {
                byId('tab-btn-places').focus();
            }
        }
        if (!isAdmin && state.activeTab === 'admin') {
            switchTab('places');
            if (byId('tab-btn-places')) {
                byId('tab-btn-places').focus();
            }
        }
    }

    // --- Backend Health ---
    async function checkBackendStatus() {
        const pill = byId('backend-status-pill');
        try {
            const info = await api.getSystemInfo();
            pill.textContent = 'Backend Online';
            pill.className = 'header-pill ok';
            pill.title = (info && info.pilotArea ? info.pilotArea + ' — ' : '') + ((info && info.status) || 'ready');
        } catch (err) {
            pill.textContent = 'Backend Unreachable';
            pill.className = 'header-pill warn';
            showGlobalBanner('warning', 'Cannot reach the Spring Boot API (/api/system/info). Start the backend and database to load live data.');
        }
    }

    // --- Places ---
    function populatePlaceSelects() {
        const startSel = byId('route-start-place');
        const endSel = byId('route-end-place');
        [startSel, endSel].forEach(function (sel) {
            if (!sel) {
                return;
            }
            const prev = sel.value;
            clearChildren(sel);

            const defaultOpt = document.createElement('option');
            defaultOpt.value = '';
            defaultOpt.textContent = state.allPlacesForSelect.length > 0
                ? '-- Choose a place --'
                : '-- No places loaded --';
            sel.appendChild(defaultOpt);

            state.allPlacesForSelect.forEach(function (place) {
                const opt = document.createElement('option');
                opt.value = String(place.id);
                opt.textContent = place.name + ' (' + place.category + ' · ' + place.accessibilityStatus + ')';
                sel.appendChild(opt);
            });

            if (prev) {
                sel.value = prev;
            }
        });
    }

    function renderSelectedPlaceCard() {
        const card = byId('place-selected-card');
        const announcer = byId('place-selection-announcer');
        const place = state.selectedPlace;
        if (!place) {
            setHidden(card, true);
            if (announcer) {
                announcer.textContent = '';
            }
            return;
        }
        const meta = statusMeta(place.accessibilityStatus);
        const placeTitle = place.name || ('Place #' + place.id);
        byId('selected-place-name').textContent = placeTitle;
        const statusEl = byId('selected-place-status');
        statusEl.textContent = meta.label;
        statusEl.className = 'status-badge ' + meta.badgeClass;

        byId('selected-place-meta').textContent =
            'ID #' + place.id +
            ' · Category: ' + (place.category || 'Unspecified') +
            ' · Coordinates: ' + formatCoords(place.latitude, place.longitude, 6);

        const noticeEl = byId('selected-place-notice');
        noticeEl.textContent = meta.description;

        if (announcer) {
            announcer.textContent = 'Selected ' + placeTitle + '. Accessibility status: ' + meta.label + '.';
        }
        setHidden(card, false);
    }

    function renderFacilitiesLoading() {
        const container = byId('selected-place-facilities');
        clearChildren(container);

        const message = document.createElement('p');
        message.className = 'helper-text';
        message.textContent = 'Loading facility observations...';
        container.appendChild(message);
    }

    function renderFacilities(facilities) {
        const container = byId('selected-place-facilities');
        clearChildren(container);

        if (!Array.isArray(facilities) || facilities.length === 0) {
            const empty = document.createElement('p');
            empty.className = 'helper-text';
            empty.textContent = 'No facility observations recorded for this place. This means observations have not been logged yet, not that facilities are absent.';
            container.appendChild(empty);
            return;
        }

        const list = document.createElement('ul');
        list.className = 'facility-list';

        facilities.forEach(function (facility) {
            const item = document.createElement('li');
            item.className = 'facility-item';

            const itemHeader = document.createElement('div');
            itemHeader.className = 'facility-item-header';

            const heading = document.createElement('h5');
            heading.className = 'facility-item-title';
            heading.textContent = facility.facilityName || 'Unnamed facility';

            const fMeta = facilityStatusMeta(facility.status);
            const status = document.createElement('span');
            status.className = 'status-badge facility-status ' + fMeta.badgeClass;
            status.textContent = fMeta.label;

            itemHeader.appendChild(heading);
            itemHeader.appendChild(status);
            item.appendChild(itemHeader);

            const category = document.createElement('p');
            category.className = 'helper-text';
            category.textContent = 'Category: ' + (facility.category || 'Unspecified');
            item.appendChild(category);

            if (facility.description) {
                const description = document.createElement('p');
                description.textContent = facility.description;
                item.appendChild(description);
            }

            if (facility.measuredValue !== null && facility.measuredValue !== undefined && String(facility.measuredValue).trim() !== '') {
                const measurement = document.createElement('p');
                measurement.className = 'facility-measurement';
                measurement.textContent =
                    'Measured value: ' + facility.measuredValue +
                    (facility.unit ? ' ' + facility.unit : '');
                item.appendChild(measurement);
            }

            if (facility.observedAt) {
                const observed = document.createElement('p');
                observed.className = 'helper-text';
                observed.textContent = 'Observed: ' + formatObservedTimestamp(facility.observedAt);
                item.appendChild(observed);
            }

            list.appendChild(item);
        });

        container.appendChild(list);
    }

    async function loadSelectedPlaceFacilities(place) {
        const requestId = ++state.facilityRequestId;
        if (state.facilitiesAbortController) {
            state.facilitiesAbortController.abort();
        }
        const controller = typeof AbortController === 'function' ? new AbortController() : null;
        state.facilitiesAbortController = controller;

        renderFacilitiesLoading();

        try {
            const facilities = await api.getPlaceFacilities(
                place.id,
                controller ? { signal: controller.signal } : undefined
            );

            if (
                requestId !== state.facilityRequestId ||
                !state.selectedPlace ||
                String(state.selectedPlace.id) !== String(place.id)
            ) {
                return;
            }

            renderFacilities(facilities);
        } catch (err) {
            if (err && err.name === 'AbortError') {
                return;
            }
            if (requestId !== state.facilityRequestId) {
                return;
            }

            const container = byId('selected-place-facilities');
            clearChildren(container);

            const errorBox = document.createElement('div');
            errorBox.className = 'feedback-box error';
            errorBox.setAttribute('role', 'alert');
            errorBox.textContent = 'Facility observations could not be loaded: ' +
                (err.message || 'Please try again.');
            container.appendChild(errorBox);
        }
    }

    function selectPlace(place, focusOnMap) {
        state.selectedPlace = place;
        state.facilityRequestId++;
        if (!place && state.facilitiesAbortController) {
            state.facilitiesAbortController.abort();
            state.facilitiesAbortController = null;
        }

        renderSelectedPlaceCard();
        renderPlacesList();

        if (place) {
            loadSelectedPlaceFacilities(place);
        } else {
            clearChildren(byId('selected-place-facilities'));
        }
        if (state.mapInstance) {
            state.mapInstance.renderPlaces(state.places, place ? place.id : null);
            if (focusOnMap && place) {
                state.mapInstance.focusPlace(place);
            }
        }
    }

    function renderPlacesList() {
        const list = byId('places-list');
        const countLabel = byId('places-count-label');
        clearChildren(list);

        if (!state.places || state.places.length === 0) {
            countLabel.textContent = '0 places found.';
            const empty = document.createElement('li');
            empty.className = 'empty-state';
            empty.textContent = 'No places matched your search, or no place data has been loaded into the backend database yet. Accessibility information is currently unavailable or unverified.';
            list.appendChild(empty);
            return;
        }

        countLabel.textContent = 'Showing ' + state.places.length + ' place' + (state.places.length === 1 ? '' : 's') + ' from backend.';

        state.places.forEach(function (place) {
            const meta = statusMeta(place.accessibilityStatus);
            const li = document.createElement('li');
            li.className = 'item-card' + (state.selectedPlace && state.selectedPlace.id === place.id ? ' selected' : '');

            const header = document.createElement('div');
            header.className = 'item-card-header';

            const title = document.createElement('h3');
            title.className = 'item-card-title';
            title.textContent = place.name || ('Place #' + place.id);

            const badge = document.createElement('span');
            badge.className = 'status-badge ' + meta.badgeClass;
            badge.textContent = meta.shortLabel;

            header.appendChild(title);
            header.appendChild(badge);

            const sub = document.createElement('p');
            sub.className = 'item-card-meta';
            sub.textContent = (place.category || 'Unspecified') + ' · ' + formatCoords(place.latitude, place.longitude, 5);

            const actions = document.createElement('div');
            actions.className = 'btn-row';
            const inspectBtn = document.createElement('button');
            inspectBtn.type = 'button';
            inspectBtn.className = 'btn btn-sm';
            inspectBtn.textContent = 'Inspect on Map';
            inspectBtn.setAttribute('aria-label', 'Inspect ' + (place.name || ('Place #' + place.id)) + ' on map');
            inspectBtn.addEventListener('click', function () {
                selectPlace(place, true);
            });
            actions.appendChild(inspectBtn);

            li.appendChild(header);
            li.appendChild(sub);
            li.appendChild(actions);
            list.appendChild(li);
        });
    }

    async function loadPlaces(filters) {
        const requestId = ++state.placesRequestId;
        if (state.placesAbortController) {
            state.placesAbortController.abort();
        }
        const controller = typeof AbortController === 'function' ? new AbortController() : null;
        state.placesAbortController = controller;

        const feedback = byId('places-feedback');
        hideFeedback(feedback);
        const countLabel = byId('places-count-label');
        countLabel.textContent = 'Loading places...';

        try {
            const places = await api.getPlaces(filters || {}, controller ? { signal: controller.signal } : undefined);
            if (requestId !== state.placesRequestId) {
                return;
            }
            state.places = Array.isArray(places) ? places : [];
            const hasFilter = filters && ((filters.query && String(filters.query).trim() !== '') || (filters.category && String(filters.category).trim() !== ''));
            if (!hasFilter) {
                state.allPlacesForSelect = state.places.slice();
                populatePlaceSelects();
                populateDatalists();
            } else if (state.allPlacesForSelect.length === 0 && state.places.length > 0) {
                state.allPlacesForSelect = state.places.slice();
                populatePlaceSelects();
                populateDatalists();
            }
            renderPlacesList();
            if (state.selectedPlace) {
                const updatedSelected = state.places.find(function (p) {
                    return String(p.id) === String(state.selectedPlace.id);
                }) || state.allPlacesForSelect.find(function (p) {
                    return String(p.id) === String(state.selectedPlace.id);
                });
                if (updatedSelected) {
                    state.selectedPlace = updatedSelected;
                    renderSelectedPlaceCard();
                }
            }
            if (state.mapInstance) {
                state.mapInstance.renderPlaces(state.places, state.selectedPlace ? state.selectedPlace.id : null);
            }
        } catch (err) {
            if (err && err.name === 'AbortError') {
                return;
            }
            if (requestId !== state.placesRequestId) {
                return;
            }
            const info = formatError(err, 'Could not load places.');
            state.places = [];
            renderPlacesList();
            showFeedback(feedback, 'error', info.message, info.fields);
        }
    }

    // --- Route Planner ---
    function syncRouteEndpointInputs(which) {
        const mode = byId('route-' + which + '-mode').value;
        setHidden(byId('route-' + which + '-place-group'), mode !== 'place');
        setHidden(byId('route-' + which + '-coords-group'), mode !== 'coords');
        setHidden(byId('route-' + which + '-node-group'), mode !== 'node');
    }

    function readRouteEndpoint(which) {
        const mode = byId('route-' + which + '-mode').value;
        const prefix = which === 'start' ? 'start' : 'end';
        const out = {};
        if (mode === 'place') {
            const val = byId('route-' + which + '-place').value;
            if (!val) {
                throw new Error('Please select a ' + which + ' place.');
            }
            out[prefix + 'PlaceId'] = Number(val);
        } else if (mode === 'coords') {
            const coords = parseCoordinatePair(
                byId('route-' + which + '-lat').value,
                byId('route-' + which + '-lng').value,
                which
            );
            out[prefix + 'Latitude'] = coords.latitude;
            out[prefix + 'Longitude'] = coords.longitude;
        } else {
            const rawNode = byId('route-' + which + '-node').value.trim();
            const nodeId = Number(rawNode);
            if (rawNode === '' || !Number.isInteger(nodeId) || nodeId <= 0) {
                throw new Error('Please enter a valid positive ' + which + ' node ID.');
            }
            out[prefix + 'NodeId'] = nodeId;
        }
        return out;
    }

    function updateSpeechButtons() {
        const speakBtn = byId('route-speak-btn');
        const stopBtn = byId('route-stop-speak-btn');
        if (!speakBtn || !stopBtn) {
            return;
        }
        const hasSpeech = 'speechSynthesis' in global;
        const hasDirections = Boolean(
            state.lastRoute &&
            Array.isArray(state.lastRoute.directions) &&
            state.lastRoute.directions.length > 0
        );
        setHidden(speakBtn, !hasSpeech || !hasDirections);
        setHidden(stopBtn, !hasSpeech || !hasDirections);
        setHidden(byId('route-speech-unavailable-note'), hasSpeech || !hasDirections);
        speakBtn.textContent = state.isSpeaking ? 'Restart Reading' : 'Read Directions';
        stopBtn.disabled = !state.isSpeaking;
    }

    function stopSpeakingDirections(announceStop) {
        if ('speechSynthesis' in global) {
            global.speechSynthesis.cancel();
        }
        const wasSpeaking = state.isSpeaking;
        state.isSpeaking = false;
        updateSpeechButtons();
        const statusEl = byId('route-speech-status');
        if (statusEl && announceStop && wasSpeaking) {
            statusEl.textContent = 'Stopped reading route directions.';
        }
    }

    function renderRouteResult(result) {
        const card = byId('route-result-card');
        if (!result) {
            stopSpeakingDirections(false);
            setHidden(card, true);
            return;
        }

        const vKey = String(result.verificationStatus || 'UNVERIFIED').toUpperCase();
        const vMeta = cfg.ROUTE_VERIFICATION_STATUSES[vKey] || cfg.ROUTE_VERIFICATION_STATUSES.UNVERIFIED;

        byId('route-result-title').textContent = result.routeFound
            ? 'Route Found (' + Number(result.totalDistanceMeters || 0).toFixed(1) + ' m)'
            : 'No Accessible Route Found';

        const badge = byId('route-verification-badge');
        badge.textContent = vMeta.label;
        badge.className = 'status-badge ' + vMeta.badgeClass;

        byId('route-result-summary').textContent = (result.message || vMeta.description);

        const alertEl = byId('route-verification-alert');
        if (alertEl) {
            if (result.routeFound && vKey === 'UNVERIFIED') {
                alertEl.textContent = 'UNVERIFIED ROUTE: Pedestrian segments along this path have not been verified by approved field surveys. Do not assume this route is accessible.';
                setHidden(alertEl, false);
            } else if (result.routeFound && vKey === 'PARTIALLY_VERIFIED') {
                alertEl.textContent = 'PARTIALLY VERIFIED ROUTE: Only some segments have approved accessibility surveys. Review the unverified warnings carefully before travelling.';
                setHidden(alertEl, false);
            } else {
                alertEl.textContent = '';
                setHidden(alertEl, true);
            }
        }

        const warningsList = byId('route-warnings-list');
        clearChildren(warningsList);
        const warnings = Array.isArray(result.warnings) ? result.warnings : [];
        if (warnings.length > 0) {
            warnings.forEach(function (w) {
                const li = document.createElement('li');
                li.textContent = w;
                warningsList.appendChild(li);
            });
            setHidden(byId('route-warnings-container'), false);
        } else {
            setHidden(byId('route-warnings-container'), true);
        }

        const dirList = byId('route-directions-list');
        clearChildren(dirList);
        const directions = Array.isArray(result.directions) ? result.directions : [];
        if (directions.length > 0) {
            directions.forEach(function (d) {
                const li = document.createElement('li');
                li.textContent = d;
                dirList.appendChild(li);
            });
            setHidden(byId('route-directions-container'), false);
        } else {
            setHidden(byId('route-directions-container'), true);
        }
        updateSpeechButtons();

        setHidden(card, false);
    }

    async function handleRouteCalculate(event) {
        event.preventDefault();
        const feedback = byId('route-feedback');
        hideFeedback(feedback);
        stopSpeakingDirections(false);

        let payload;
        try {
            const start = readRouteEndpoint('start');
            const end = readRouteEndpoint('end');
            const minWidthRaw = byId('route-min-width').value.trim();
            const maxSlopeRaw = byId('route-max-slope').value.trim();

            let minWidthCm = null;
            if (minWidthRaw !== '') {
                minWidthCm = Number(minWidthRaw);
                if (!Number.isFinite(minWidthCm) || minWidthCm < 0) {
                    throw new Error('Minimum width must be a non-negative number.');
                }
            }

            let maxSlopePercent = null;
            if (maxSlopeRaw !== '') {
                maxSlopePercent = Number(maxSlopeRaw);
                if (!Number.isFinite(maxSlopePercent) || maxSlopePercent < 0 || maxSlopePercent > 100) {
                    throw new Error('Maximum slope must be between 0 and 100%.');
                }
            }

            payload = Object.assign({}, start, end, {
                stepFree: byId('route-step-free').checked,
                avoidUnknown: byId('route-avoid-unknown').checked,
                tactileGuidance: byId('route-tactile').checked,
                audibleGuidance: byId('route-audible').checked,
                minWidthCm: minWidthCm,
                maxSlopePercent: maxSlopePercent
            });
        } catch (validationErr) {
            showFeedback(feedback, 'warning', validationErr.message);
            return;
        }

        const submitBtn = event.target ? event.target.querySelector('button[type="submit"]') : null;
        showFeedback(feedback, 'info', 'Calculating accessible route...');
        setButtonBusy(submitBtn, true, 'Calculating...');
        try {
            const result = await api.calculateRoute(payload);
            state.lastRoute = result;
            hideFeedback(feedback);
            renderRouteResult(result);
            if (state.mapInstance) {
                state.mapInstance.renderRoute(result);
            }
            if (!result.routeFound) {
                showFeedback(feedback, 'warning', result.message || 'No matching route found.');
            } else if (state.preferences.voiceAssistance && 'speechSynthesis' in global) {
                speakDirections();
            }
        } catch (err) {
            state.lastRoute = null;
            renderRouteResult(null);
            if (state.mapInstance) {
                state.mapInstance.clearRoute();
            }
            const info = formatError(err, 'Route calculation failed.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(submitBtn, false);
        }
    }

    function speakDirections() {
        if (!('speechSynthesis' in global) || !state.lastRoute || !Array.isArray(state.lastRoute.directions)) {
            updateSpeechButtons();
            return;
        }
        const text = state.lastRoute.directions.join('. ');
        if (!text) {
            return;
        }
        global.speechSynthesis.cancel();
        const statusEl = byId('route-speech-status');
        const utterance = new global.SpeechSynthesisUtterance(text);
        utterance.onstart = function () {
            state.isSpeaking = true;
            updateSpeechButtons();
            if (statusEl) {
                statusEl.textContent = 'Reading route directions aloud.';
            }
        };
        utterance.onend = function () {
            state.isSpeaking = false;
            updateSpeechButtons();
        };
        utterance.onerror = function () {
            state.isSpeaking = false;
            updateSpeechButtons();
            if (statusEl) {
                statusEl.textContent = 'Voice playback stopped or could not complete.';
            }
        };
        state.isSpeaking = true;
        updateSpeechButtons();
        global.speechSynthesis.speak(utterance);
    }

    // --- Barriers ---
    function renderBarriersList() {
        const list = byId('barriers-list');
        clearChildren(list);

        if (!state.barriers || state.barriers.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'empty-state';
            empty.textContent = 'No approved barriers are currently published.';
            list.appendChild(empty);
            return;
        }

        state.barriers.forEach(function (barrier) {
            const li = document.createElement('li');
            li.className = 'item-card';

            const header = document.createElement('div');
            header.className = 'item-card-header';
            const title = document.createElement('strong');
            title.textContent = barrier.barrierType || 'Barrier #' + barrier.barrierId;
            const badge = document.createElement('span');
            badge.className = 'status-badge ' + reviewBadgeClass(barrier.status);
            badge.textContent = barrier.status || 'APPROVED';
            header.appendChild(title);
            header.appendChild(badge);

            const desc = document.createElement('p');
            desc.className = 'item-card-meta';
            desc.textContent = barrier.description || '';

            const target = barrier.placeId != null
                ? 'Place #' + barrier.placeId
                : (barrier.edgeId != null ? 'Edge #' + barrier.edgeId : 'Node #' + barrier.nodeId);
            const coords = document.createElement('p');
            coords.className = 'item-card-meta';
            coords.textContent = target + ' · ' + formatCoords(barrier.latitude, barrier.longitude, 5);

            li.appendChild(header);
            li.appendChild(desc);
            li.appendChild(coords);
            list.appendChild(li);
        });
    }

    async function loadBarriers() {
        try {
            const barriers = await api.getBarriers();
            state.barriers = Array.isArray(barriers) ? barriers : [];
            renderBarriersList();
            if (state.mapInstance) {
                const show = byId('toggle-barriers-layer').checked;
                state.mapInstance.renderBarriers(state.barriers, show);
            }
        } catch (err) {
            const info = formatError(err, 'Could not load barriers.');
            showFeedback(byId('barrier-feedback'), 'error', info.message);
        }
    }

    async function handleBarrierSubmit(event) {
        event.preventDefault();
        const feedback = byId('barrier-feedback');
        hideFeedback(feedback);

        const targetType = byId('barrier-target-type').value;
        const targetIdRaw = byId('barrier-target-id').value.trim();
        const targetId = Number(targetIdRaw);
        const barrierType = byId('barrier-type-input').value.trim();
        const description = byId('barrier-description-input').value.trim();

        if (!barrierType) {
            showFeedback(feedback, 'warning', 'Please enter a barrier type.');
            return;
        }
        if (!description) {
            showFeedback(feedback, 'warning', 'Please enter a barrier description.');
            return;
        }
        if (targetIdRaw === '' || !Number.isInteger(targetId) || targetId <= 0) {
            showFeedback(feedback, 'warning', 'Please provide a positive target ID.');
            return;
        }

        let coords;
        try {
            coords = parseCoordinatePair(
                byId('barrier-lat-input').value,
                byId('barrier-lng-input').value,
                'barrier'
            );
        } catch (coordErr) {
            showFeedback(feedback, 'warning', coordErr.message);
            return;
        }

        const payload = {
            barrierType: barrierType,
            description: description,
            latitude: coords.latitude,
            longitude: coords.longitude,
            placeId: targetType === 'placeId' ? targetId : null,
            edgeId: targetType === 'edgeId' ? targetId : null,
            nodeId: targetType === 'nodeId' ? targetId : null
        };

        const submitBtn = event.target ? event.target.querySelector('button[type="submit"]') : null;
        showFeedback(feedback, 'info', 'Submitting barrier report...');
        setButtonBusy(submitBtn, true, 'Submitting...');
        try {
            const created = await api.submitBarrier(payload);
            showFeedback(
                feedback,
                'success',
                'Barrier report #' + created.barrierId + ' submitted with status ' + created.status + '. It will appear on the public map once approved by an admin.'
            );
            byId('barrier-description-input').value = '';
        } catch (err) {
            const info = formatError(err, 'Could not submit barrier report.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(submitBtn, false);
        }
    }

    // --- Preferences ---
    async function loadPreferences() {
        if (!state.user) {
            return;
        }
        try {
            const prefs = await api.getPreferences();
            state.preferences = Object.assign({}, cfg.DEFAULT_PREFERENCES, prefs);
            syncPreferencesForm();
            applyDisplayPreferences();
            applyPreferencesToRouteForm();
        } catch (err) {
            // 401 handled gracefully if session expired
           if (err && err.status === 401) {
    state.user = null;
    updateAuthUI();
    clearSessionUIArtifacts();
}
        }
    }

    function readPreferencesForm() {
        const minWidthRaw = byId('pref-min-width').value.trim();
        const maxSlopeRaw = byId('pref-max-slope').value.trim();
        return {
            stepFree: byId('pref-step-free').checked,
            avoidUnknown: byId('pref-avoid-unknown').checked,
            minWidthCm: minWidthRaw === '' ? null : Number(minWidthRaw),
            maxSlopePercent: maxSlopeRaw === '' ? null : Number(maxSlopeRaw),
            voiceAssistance: byId('pref-voice').checked,
            tactileGuidance: byId('pref-tactile').checked,
            audibleGuidance: byId('pref-audible').checked,
            highContrast: byId('pref-high-contrast').checked,
            largeText: byId('pref-large-text').checked,
            visualGuidance: byId('pref-visual').checked,
            vibrationGuidance: byId('pref-vibration').checked
        };
    }

    async function handlePreferencesSave(event) {
        event.preventDefault();
        const feedback = byId('prefs-feedback');
        hideFeedback(feedback);
        const payload = readPreferencesForm();

        if (payload.minWidthCm !== null && (!Number.isFinite(payload.minWidthCm) || payload.minWidthCm < 0 || payload.minWidthCm > 9999.99)) {
            showFeedback(feedback, 'warning', 'Minimum width must be between 0 and 9999.99 cm.');
            return;
        }
        if (payload.maxSlopePercent !== null && (!Number.isFinite(payload.maxSlopePercent) || payload.maxSlopePercent < 0 || payload.maxSlopePercent > 100)) {
            showFeedback(feedback, 'warning', 'Maximum slope must be between 0 and 100%.');
            return;
        }

        if (!state.user) {
            state.preferences = Object.assign({}, state.preferences, payload);
            applyDisplayPreferences();
            applyPreferencesToRouteForm();
            showFeedback(feedback, 'info', 'Preferences applied to this browser session. Sign in to save them permanently to your account.');
            return;
        }

        const saveBtn = byId('prefs-save-btn');
        showFeedback(feedback, 'info', 'Saving preferences...');
        setButtonBusy(saveBtn, true, 'Saving...');
        try {
            const updated = await api.updatePreferences(payload);
            state.preferences = Object.assign({}, cfg.DEFAULT_PREFERENCES, updated);
            syncPreferencesForm();
            applyDisplayPreferences();
            applyPreferencesToRouteForm();
            showFeedback(feedback, 'success', 'Accessibility preferences saved to your account.');
        } catch (err) {
            const info = formatError(err, 'Could not save preferences.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(saveBtn, false);
        }
    }

  function clearSessionUIArtifacts() {
    hideFeedback(byId('barrier-feedback'));
    hideFeedback(byId('prefs-feedback'));
    hideFeedback(byId('survey-feedback'));
    hideFeedback(byId('admin-feedback'));

    if (!state.user) {
        clearChildren(byId('surveys-list'));
        clearChildren(byId('admin-surveys-list'));
        clearChildren(byId('admin-barriers-list'));
    }
}
 async function restoreSession() {
    try {
        const user = await api.getMe();
        state.user = user;
    } catch (err) {
        state.user = null;
    }

    updateAuthUI();
    clearSessionUIArtifacts();

    if (state.user) {
        await loadPreferences();

        const role = String(state.user.role || '').toUpperCase();

        if (role === 'VOLUNTEER' || role === 'ADMIN') {
            await loadSurveys();
        }

        if (role === 'ADMIN') {
            await loadAdminQueues();
        }
    }
}

    async function handleLogin(event) {
        event.preventDefault();
        const feedback = byId('account-feedback');
        hideFeedback(feedback);

        const email = byId('login-email').value.trim();
        const password = byId('login-password').value;
        const submitBtn = event.target ? event.target.querySelector('button[type="submit"]') : null;

        showFeedback(feedback, 'info', 'Signing in...');
        setButtonBusy(submitBtn, true, 'Signing in...');
        try {
            const user = await api.login({ email: email, password: password });
            byId('login-password').value = '';
            state.user = user;
            updateAuthUI();
            clearSessionUIArtifacts();
            await loadPreferences();
            const role = String(user.role || '').toUpperCase();
            if (role === 'VOLUNTEER' || role === 'ADMIN') {
                await loadSurveys();
            }
            if (role === 'ADMIN') {
                await loadAdminQueues();
            }
            showFeedback(feedback, 'success', 'Signed in as ' + user.name + ' (' + user.role + ').');
        } catch (err) {
            const info = formatError(err, 'Sign in failed.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(submitBtn, false);
        }
    }

    async function handleRegister(event) {
        event.preventDefault();
        const feedback = byId('account-feedback');
        hideFeedback(feedback);

        const name = byId('register-name').value.trim();
        const email = byId('register-email').value.trim();
        const password = byId('register-password').value;
        const submitBtn = event.target ? event.target.querySelector('button[type="submit"]') : null;

        showFeedback(feedback, 'info', 'Creating account...');
        setButtonBusy(submitBtn, true, 'Registering...');
        try {
            const user = await api.register({ name: name, email: email, password: password });
            byId('register-password').value = '';
            state.user = user;
            updateAuthUI();
            clearSessionUIArtifacts();
            await loadPreferences();
            showFeedback(feedback, 'success', 'Account created and signed in as ' + user.name + ' (role: ' + user.role + ').');
        } catch (err) {
            const info = formatError(err, 'Registration failed.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(submitBtn, false);
        }
    }

    async function handleLogout() {
        const feedback = byId('account-feedback');
        hideFeedback(feedback);
        const logoutBtn = byId('logout-btn');
        setButtonBusy(logoutBtn, true, 'Signing out...');
        try {
            await api.logout();
        } catch (_ignored) {
            // Clear client auth state regardless
        } finally {
            setButtonBusy(logoutBtn, false);
        }
        state.user = null;
        state.preferences = Object.assign({}, cfg.DEFAULT_PREFERENCES);
        syncPreferencesForm();
        applyDisplayPreferences();
        applyPreferencesToRouteForm();
        updateAuthUI();
        clearSessionUIArtifacts();
        showFeedback(feedback, 'info', 'You have signed out.');
    }

    // --- Volunteer Surveys ---
    function syncSurveyTypeFields() {
        const surveyType = byId('survey-type-select').value;
        setHidden(byId('survey-status-group'), surveyType === 'NODE');
        setHidden(byId('survey-edge-fields'), surveyType !== 'EDGE');
        setHidden(byId('survey-node-fields'), surveyType !== 'NODE');
    }

    function buildSurveyPayload(surveyType) {
        const payload = {};
        const notes = byId('survey-notes-input').value.trim();
        if (notes) {
            payload.notes = notes;
        }

        if (surveyType === 'PLACE') {
            payload.accessibilityStatus = byId('survey-accessibility-status').value;
        } else if (surveyType === 'EDGE') {
            payload.accessibilityStatus = byId('survey-accessibility-status').value;
            const widthVal = byId('survey-edge-width').value.trim();
            const slopeVal = byId('survey-edge-slope').value.trim();
            const surfaceVal = byId('survey-edge-surface').value.trim();
            if (widthVal !== '') {
                payload.widthCm = Number(widthVal);
            }
            if (slopeVal !== '') {
                payload.slopePercent = Number(slopeVal);
            }
            if (surfaceVal !== '') {
                payload.surfaceCondition = surfaceVal;
            }
            payload.hasStairs = byId('survey-edge-stairs').checked;
            payload.hasTactilePaving = byId('survey-edge-tactile').checked;
            payload.hasOverheadObstacle = byId('survey-edge-overhead').checked;
            payload.hasOpenDrain = byId('survey-edge-drain').checked;
            payload.hasOpenManhole = byId('survey-edge-manhole').checked;
            payload.blocked = byId('survey-edge-blocked').checked;
        } else if (surveyType === 'NODE') {
            const landmark = byId('survey-node-landmark').value.trim();
            if (landmark) {
                payload.landmarkDescription = landmark;
            }
            payload.hasAudibleSignal = byId('survey-node-audible').checked;
            payload.hasTrafficSignal = byId('survey-node-traffic').checked;
            payload.hasTactileWarning = byId('survey-node-tactile').checked;
        }
        return payload;
    }

    function renderSurveysList(surveys) {
        const list = byId('surveys-list');
        clearChildren(list);

        if (!Array.isArray(surveys) || surveys.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'empty-state';
            empty.textContent = 'No surveys found for this filter.';
            list.appendChild(empty);
            return;
        }

        surveys.forEach(function (survey) {
            const li = document.createElement('li');
            li.className = 'item-card';

            const header = document.createElement('div');
            header.className = 'item-card-header';
            const title = document.createElement('strong');
            const targetText = survey.placeId != null
                ? 'Place #' + survey.placeId
                : (survey.edgeId != null ? 'Edge #' + survey.edgeId : 'Node #' + survey.nodeId);
            title.textContent = 'Survey #' + survey.surveyId + ' (' + survey.surveyType + ' · ' + targetText + ')';

            const badge = document.createElement('span');
            badge.className = 'status-badge ' + reviewBadgeClass(survey.status);
            badge.textContent = survey.status;
            header.appendChild(title);
            header.appendChild(badge);

            const meta = document.createElement('p');
            meta.className = 'item-card-meta';
            meta.textContent = 'Payload: ' + JSON.stringify(survey.payload);

            li.appendChild(header);
            li.appendChild(meta);

            if (survey.reviewNotes) {
                const notes = document.createElement('p');
                notes.className = 'item-card-meta';
                notes.textContent = 'Review notes: ' + survey.reviewNotes;
                li.appendChild(notes);
            }

            list.appendChild(li);
        });
    }

    async function loadSurveys() {
        const feedback = byId('survey-feedback');
        try {
            const statusFilter = byId('survey-status-filter').value;
            const surveys = await api.listSurveys(statusFilter);
            renderSurveysList(surveys);
        } catch (err) {
            const info = formatError(err, 'Could not load surveys.');
            showFeedback(feedback, 'error', info.message);
        }
    }

    async function handleSurveySubmit(event) {
        event.preventDefault();
        const feedback = byId('survey-feedback');
        hideFeedback(feedback);

        const surveyType = byId('survey-type-select').value;
        const targetId = Number(byId('survey-target-id').value);
        if (!Number.isInteger(targetId) || targetId <= 0) {
            showFeedback(feedback, 'warning', 'Please enter a positive target ID.');
            return;
        }

        const request = {
            surveyType: surveyType,
            placeId: surveyType === 'PLACE' ? targetId : null,
            edgeId: surveyType === 'EDGE' ? targetId : null,
            nodeId: surveyType === 'NODE' ? targetId : null,
            payload: buildSurveyPayload(surveyType)
        };

        if (surveyType === 'EDGE') {
            if (request.payload.widthCm !== undefined && (!Number.isFinite(request.payload.widthCm) || request.payload.widthCm < 0)) {
                showFeedback(feedback, 'warning', 'Edge width must be a non-negative number.');
                return;
            }
            if (request.payload.slopePercent !== undefined && (!Number.isFinite(request.payload.slopePercent) || request.payload.slopePercent < 0 || request.payload.slopePercent > 100)) {
                showFeedback(feedback, 'warning', 'Edge slope must be between 0 and 100%.');
                return;
            }
        }

        const submitBtn = event.target ? event.target.querySelector('button[type="submit"]') : null;
        showFeedback(feedback, 'info', 'Submitting survey...');
        setButtonBusy(submitBtn, true, 'Submitting...');
        try {
            const created = await api.submitSurvey(request);
            showFeedback(
                feedback,
                'success',
                'Survey #' + created.surveyId + ' submitted with status ' + created.status + '. Pending admin verification.'
            );
            byId('survey-notes-input').value = '';
            await loadSurveys();
        } catch (err) {
            const info = formatError(err, 'Could not submit survey.');
            showFeedback(feedback, 'error', info.message, info.fields);
        } finally {
            setButtonBusy(submitBtn, false);
        }
    }

    // --- Admin Review ---
    function createAdminReviewControls(itemLabel, onDecision) {
        const wrapper = document.createElement('div');
        wrapper.style.marginTop = '0.5rem';

        const notesInput = document.createElement('input');
        notesInput.type = 'text';
        notesInput.placeholder = 'Optional review notes';
        notesInput.setAttribute('aria-label', 'Optional review notes for ' + itemLabel);
        notesInput.maxLength = 1000;
        notesInput.style.marginBottom = '0.4rem';

        const btnRow = document.createElement('div');
        btnRow.className = 'btn-row';

        const approveBtn = document.createElement('button');
        approveBtn.type = 'button';
        approveBtn.className = 'btn btn-sm btn-primary';
        approveBtn.textContent = 'Approve';
        approveBtn.setAttribute('aria-label', 'Approve ' + itemLabel);

        const rejectBtn = document.createElement('button');
        rejectBtn.type = 'button';
        rejectBtn.className = 'btn btn-sm btn-danger';
        rejectBtn.textContent = 'Reject';
        rejectBtn.setAttribute('aria-label', 'Reject ' + itemLabel);

        async function submitDecision(decision, activeBtn) {
            approveBtn.disabled = true;
            rejectBtn.disabled = true;
            setButtonBusy(activeBtn, true, decision === 'APPROVED' ? 'Approving...' : 'Rejecting...');
            try {
                await onDecision(decision, notesInput.value.trim());
            } finally {
                setButtonBusy(activeBtn, false);
                approveBtn.disabled = false;
                rejectBtn.disabled = false;
            }
        }

        approveBtn.addEventListener('click', function () {
            submitDecision('APPROVED', approveBtn);
        });

        rejectBtn.addEventListener('click', function () {
            submitDecision('REJECTED', rejectBtn);
        });

        btnRow.appendChild(approveBtn);
        btnRow.appendChild(rejectBtn);
        wrapper.appendChild(notesInput);
        wrapper.appendChild(btnRow);
        return wrapper;
    }

    async function loadAdminQueues() {
        const feedback = byId('admin-feedback');
        hideFeedback(feedback);
        const surveysList = byId('admin-surveys-list');
        const barriersList = byId('admin-barriers-list');
        clearChildren(surveysList);
        clearChildren(barriersList);

        try {
            const results = await Promise.all([
                api.adminListSurveys('PENDING'),
                api.adminListBarriers('PENDING')
            ]);
            const pendingSurveys = Array.isArray(results[0]) ? results[0] : [];
            const pendingBarriers = Array.isArray(results[1]) ? results[1] : [];

            if (pendingSurveys.length === 0) {
                const empty = document.createElement('li');
                empty.className = 'empty-state';
                empty.textContent = 'No pending surveys to review.';
                surveysList.appendChild(empty);
            } else {
                pendingSurveys.forEach(function (survey) {
                    const li = document.createElement('li');
                    li.className = 'item-card';

                    const title = document.createElement('strong');
                    title.textContent = 'Survey #' + survey.surveyId + ' · ' + survey.surveyType;
                    const meta = document.createElement('p');
                    meta.className = 'item-card-meta';
                    meta.textContent = 'Payload: ' + JSON.stringify(survey.payload);

                    li.appendChild(title);
                    li.appendChild(meta);
                    li.appendChild(createAdminReviewControls('Survey #' + survey.surveyId, async function (decision, notes) {
                        showFeedback(feedback, 'info', 'Submitting review decision...');
                        try {
                            await api.adminReviewSurvey(survey.surveyId, { decision: decision, notes: notes || null });
                            showFeedback(feedback, 'success', 'Survey #' + survey.surveyId + ' marked ' + decision + '.');
                            await Promise.all([loadAdminQueues(), loadPlaces(), loadSurveys()]);
                        } catch (err) {
                            const info = formatError(err, 'Survey review failed.');
                            showFeedback(feedback, 'error', info.message, info.fields);
                        }
                    }));
                    surveysList.appendChild(li);
                });
            }

            if (pendingBarriers.length === 0) {
                const emptyB = document.createElement('li');
                emptyB.className = 'empty-state';
                emptyB.textContent = 'No pending barrier reports to review.';
                barriersList.appendChild(emptyB);
            } else {
                pendingBarriers.forEach(function (barrier) {
                    const li = document.createElement('li');
                    li.className = 'item-card';

                    const title = document.createElement('strong');
                    title.textContent = 'Barrier #' + barrier.barrierId + ' · ' + barrier.barrierType;
                    const meta = document.createElement('p');
                    meta.className = 'item-card-meta';
                    meta.textContent = barrier.description + ' (' + formatCoords(barrier.latitude, barrier.longitude, 5) + ')';

                    li.appendChild(title);
                    li.appendChild(meta);
                    li.appendChild(createAdminReviewControls('Barrier #' + barrier.barrierId, async function (decision, notes) {
                        showFeedback(feedback, 'info', 'Submitting review decision...');
                        try {
                            await api.adminReviewBarrier(barrier.barrierId, { decision: decision, notes: notes || null });
                            showFeedback(feedback, 'success', 'Barrier #' + barrier.barrierId + ' marked ' + decision + '.');
                            await Promise.all([loadAdminQueues(), loadBarriers()]);
                        } catch (err) {
                            const info = formatError(err, 'Barrier review failed.');
                            showFeedback(feedback, 'error', info.message, info.fields);
                        }
                    }));
                    barriersList.appendChild(li);
                });
            }
        } catch (err) {
            const info = formatError(err, 'Could not load admin review queues.');
            showFeedback(feedback, 'error', info.message, info.fields);
        }
    }

    // --- Map Pick Helper ---
    function startMapPick(label, triggerBtn, onPicked) {
        if (!state.mapInstance) {
            return;
        }
        state.lastPickTriggerBtn = triggerBtn || null;
        byId('pick-mode-text').textContent = label + ' — click on the map.';
        setHidden(byId('pick-mode-bar'), false);
        state.mapInstance.setPickMode(label, function (coords) {
            setHidden(byId('pick-mode-bar'), true);
            state.mapInstance.showPickedPin(coords.latitude, coords.longitude, label);
            onPicked(coords);
            if (state.lastPickTriggerBtn) {
                state.lastPickTriggerBtn.focus();
                state.lastPickTriggerBtn = null;
            }
        });
    }

    function cancelMapPick() {
        setHidden(byId('pick-mode-bar'), true);
        if (state.mapInstance) {
            state.mapInstance.clearPickMode();
        }
        if (state.lastPickTriggerBtn) {
            state.lastPickTriggerBtn.focus();
            state.lastPickTriggerBtn = null;
        }
    }

    // --- Event Binding & Init ---
    function bindEvents() {
        byId('global-banner-close').addEventListener('click', function () {
            setHidden(byId('global-banner'), true);
        });

        byId('toggle-contrast-btn').addEventListener('click', function () {
            state.preferences.highContrast = !state.preferences.highContrast;
            byId('pref-high-contrast').checked = state.preferences.highContrast;
            applyDisplayPreferences();
        });

        byId('toggle-large-text-btn').addEventListener('click', function () {
            state.preferences.largeText = !state.preferences.largeText;
            byId('pref-large-text').checked = state.preferences.largeText;
            applyDisplayPreferences();
        });

        const tabButtons = Array.from(document.querySelectorAll('.tab-btn'));
        tabButtons.forEach(function (btn) {
            btn.addEventListener('click', function () {
                switchTab(btn.getAttribute('data-tab'));
            });
            btn.addEventListener('keydown', function (event) {
                const visibleTabs = tabButtons.filter(function (b) {
                    return !b.classList.contains('hidden');
                });
                const idx = visibleTabs.indexOf(btn);
                if (idx === -1) {
                    return;
                }
                let nextIdx = -1;
                if (event.key === 'ArrowRight') {
                    nextIdx = (idx + 1) % visibleTabs.length;
                } else if (event.key === 'ArrowLeft') {
                    nextIdx = (idx - 1 + visibleTabs.length) % visibleTabs.length;
                } else if (event.key === 'Home') {
                    nextIdx = 0;
                } else if (event.key === 'End') {
                    nextIdx = visibleTabs.length - 1;
                }
                if (nextIdx >= 0) {
                    event.preventDefault();
                    const nextBtn = visibleTabs[nextIdx];
                    switchTab(nextBtn.getAttribute('data-tab'));
                    nextBtn.focus();
                }
            });
        });

        function schedulePlacesSearch() {
            if (state.placesDebounceTimer) {
                clearTimeout(state.placesDebounceTimer);
            }
            state.placesDebounceTimer = setTimeout(function () {
                state.placesDebounceTimer = null;
                loadPlaces({
                    query: byId('place-query-input').value,
                    category: byId('place-category-input').value
                });
            }, 300);
        }

        // Places
        byId('place-query-input').addEventListener('input', schedulePlacesSearch);
        byId('place-category-input').addEventListener('input', schedulePlacesSearch);
        byId('place-search-form').addEventListener('submit', function (event) {
            event.preventDefault();
            if (state.placesDebounceTimer) {
                clearTimeout(state.placesDebounceTimer);
                state.placesDebounceTimer = null;
            }
            loadPlaces({
                query: byId('place-query-input').value,
                category: byId('place-category-input').value
            });
        });

        byId('place-reset-btn').addEventListener('click', function () {
            if (state.placesDebounceTimer) {
                clearTimeout(state.placesDebounceTimer);
                state.placesDebounceTimer = null;
            }
            byId('place-query-input').value = '';
            byId('place-category-input').value = '';
            state.selectedPlace = null;
            renderSelectedPlaceCard();
            loadPlaces({});
        });

        byId('selected-as-start-btn').addEventListener('click', function () {
            if (!state.selectedPlace) {
                return;
            }
            byId('route-start-mode').value = 'place';
            syncRouteEndpointInputs('start');
            byId('route-start-place').value = String(state.selectedPlace.id);
            switchTab('route');
            byId('route-start-place').focus();
        });

        byId('selected-as-end-btn').addEventListener('click', function () {
            if (!state.selectedPlace) {
                return;
            }
            byId('route-end-mode').value = 'place';
            syncRouteEndpointInputs('end');
            byId('route-end-place').value = String(state.selectedPlace.id);
            switchTab('route');
            byId('route-end-place').focus();
        });

        byId('selected-report-barrier-btn').addEventListener('click', function () {
            if (!state.selectedPlace) {
                return;
            }
            byId('barrier-target-type').value = 'placeId';
            byId('barrier-target-id').value = String(state.selectedPlace.id);
            if (Number.isFinite(Number(state.selectedPlace.latitude)) && Number.isFinite(Number(state.selectedPlace.longitude))) {
                byId('barrier-lat-input').value = Number(state.selectedPlace.latitude).toFixed(7);
                byId('barrier-lng-input').value = Number(state.selectedPlace.longitude).toFixed(7);
            }
            switchTab('barriers');
            if (state.user && byId('barrier-type-input')) {
                byId('barrier-type-input').focus();
            } else if (byId('tab-btn-barriers')) {
                byId('tab-btn-barriers').focus();
            }
        });

        byId('selected-survey-btn').addEventListener('click', function () {
            if (!state.selectedPlace) {
                return;
            }
            byId('survey-type-select').value = 'PLACE';
            syncSurveyTypeFields();
            byId('survey-target-id').value = String(state.selectedPlace.id);
            switchTab('surveys');
            byId('survey-target-id').focus();
        });

        // Route
        byId('route-start-mode').addEventListener('change', function () {
            syncRouteEndpointInputs('start');
        });
        byId('route-end-mode').addEventListener('change', function () {
            syncRouteEndpointInputs('end');
        });
        byId('pick-start-map-btn').addEventListener('click', function () {
            startMapPick('Pick Route Start', byId('pick-start-map-btn'), function (coords) {
                byId('route-start-lat').value = coords.latitude;
                byId('route-start-lng').value = coords.longitude;
            });
        });
        byId('pick-end-map-btn').addEventListener('click', function () {
            startMapPick('Pick Route Destination', byId('pick-end-map-btn'), function (coords) {
                byId('route-end-lat').value = coords.latitude;
                byId('route-end-lng').value = coords.longitude;
            });
        });
        byId('route-form').addEventListener('submit', handleRouteCalculate);
        byId('route-clear-btn').addEventListener('click', function () {
            state.lastRoute = null;
            renderRouteResult(null);
            hideFeedback(byId('route-feedback'));
            if (state.mapInstance) {
                state.mapInstance.clearRoute();
            }
        });
        byId('route-speak-btn').addEventListener('click', speakDirections);
        byId('route-stop-speak-btn').addEventListener('click', function () {
            stopSpeakingDirections(true);
        });

        // Barriers
        byId('pick-barrier-map-btn').addEventListener('click', function () {
            startMapPick('Pick Barrier Coordinates', byId('pick-barrier-map-btn'), function (coords) {
                byId('barrier-lat-input').value = coords.latitude;
                byId('barrier-lng-input').value = coords.longitude;
            });
        });
        byId('barrier-form').addEventListener('submit', handleBarrierSubmit);
        byId('refresh-barriers-btn').addEventListener('click', loadBarriers);

        // Preferences
        byId('preferences-form').addEventListener('submit', handlePreferencesSave);
        byId('prefs-apply-route-btn').addEventListener('click', function () {
            state.preferences = Object.assign({}, state.preferences, readPreferencesForm());
            applyPreferencesToRouteForm();
            switchTab('route');
            byId('route-step-free').focus();
        });

        // Account
        byId('login-form').addEventListener('submit', handleLogin);
        byId('register-form').addEventListener('submit', handleRegister);
        byId('logout-btn').addEventListener('click', handleLogout);

        // Surveys
        byId('survey-type-select').addEventListener('change', syncSurveyTypeFields);
        byId('survey-form').addEventListener('submit', handleSurveySubmit);
        byId('survey-status-filter').addEventListener('change', loadSurveys);

        // Admin
        byId('admin-refresh-btn').addEventListener('click', loadAdminQueues);

        // Map controls
        byId('map-reset-btn').addEventListener('click', function () {
            if (state.mapInstance) {
                state.mapInstance.resetView();
            }
        });
        byId('toggle-barriers-layer').addEventListener('change', function (event) {
            if (state.mapInstance) {
                state.mapInstance.renderBarriers(state.barriers, event.target.checked);
            }
        });
        byId('pick-mode-cancel-btn').addEventListener('click', cancelMapPick);

        document.addEventListener('keydown', function (event) {
            if (event.key === 'Escape' && state.mapInstance && state.mapInstance.pickCallback) {
                cancelMapPick();
            }
        });
    }

    function initMap() {
        try {
            const map = new global.AccessMap('map', {
                onPlaceSelected: function (place) {
                    selectPlace(place, false);
                },
                onPlaceDetailsRequested: function (place) {
                    selectPlace(place, false);
                    switchTab('places');
                    const card = byId('place-selected-card');
                    if (card) {
                        card.focus();
                    }
                },
                onPickModeCleared: function () {
                    setHidden(byId('pick-mode-bar'), true);
                }
            });
            map.init();
            state.mapInstance = map;
        } catch (err) {
            showGlobalBanner('warning', err.message || 'Map could not be initialized.');
        }
    }

    async function boot() {
        populateDatalists();
        syncPreferencesForm();
        applyDisplayPreferences();
        applyPreferencesToRouteForm();
        syncRouteEndpointInputs('start');
        syncRouteEndpointInputs('end');
        syncSurveyTypeFields();
        bindEvents();
        initMap();

        await Promise.all([
            checkBackendStatus(),
            loadPlaces({}),
            loadBarriers(),
            restoreSession()
        ]);
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})(window);
