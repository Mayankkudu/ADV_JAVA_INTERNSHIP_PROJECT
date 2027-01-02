/**
 * Centralized backend API client for AccessAble Mumbai.
 * Uses same-origin session cookies and parses the backend { error, fields } error shape.
 */
(function (global) {
    'use strict';

    class ApiError extends Error {
        constructor(message, status, fields) {
            super(message);
            this.name = 'ApiError';
            this.status = status;
            this.fields = fields || null;
        }
    }

    function friendlyStatusMessage(status) {
        switch (status) {
            case 400:
                return 'Please check the entered details and try again.';
            case 401:
                return 'Please sign in to perform this action.';
            case 403:
                return 'You do not have permission for this action.';
            case 404:
                return 'The requested record could not be found.';
            case 409:
                return 'This action conflicts with an existing record.';
            default:
                return status >= 500
                    ? 'The server could not complete this request right now. Please try again shortly.'
                    : 'Request could not be completed.';
        }
    }

    async function request(path, options) {
        const opts = options || {};
        const headers = new Headers(opts.headers || {});
        headers.set('Accept', 'application/json');

        let body = opts.body;
        if (body !== undefined && body !== null && typeof body !== 'string') {
            headers.set('Content-Type', 'application/json');
            body = JSON.stringify(body);
        }

        let response;
        try {
            response = await fetch(path, {
                method: opts.method || 'GET',
                headers: headers,
                body: body,
                credentials: 'same-origin',
                signal: opts.signal
            });
        } catch (networkErr) {
            if (networkErr && networkErr.name === 'AbortError') {
                throw networkErr;
            }
            throw new ApiError(
                'Cannot reach the AccessAble Mumbai server. Please check that the Spring Boot backend is running.',
                0,
                null
            );
        }

        if (response.status === 204) {
            return null;
        }

        const contentType = response.headers.get('content-type') || '';
        const text = await response.text();
        let data = null;

        if (text) {
            if (contentType.includes('application/json')) {
                try {
                    data = JSON.parse(text);
                } catch (_parseErr) {
                    data = null;
                }
            } else {
                try {
                    data = JSON.parse(text);
                } catch (_ignored) {
                    data = null;
                }
            }
        }

        if (!response.ok) {
            const backendError = data && typeof data.error === 'string' && data.error.trim()
                ? data.error.trim()
                : friendlyStatusMessage(response.status);
            const fields = data && data.fields && typeof data.fields === 'object'
                ? data.fields
                : null;
            throw new ApiError(backendError, response.status, fields);
        }

        return data;
    }

    function buildQueryString(params) {
        const search = new URLSearchParams();
        if (!params) {
            return '';
        }
        Object.keys(params).forEach(function (key) {
            const value = params[key];
            if (value !== undefined && value !== null && String(value).trim() !== '') {
                search.set(key, String(value).trim());
            }
        });
        const qs = search.toString();
        return qs ? '?' + qs : '';
    }

    const ApiClient = {
        ApiError: ApiError,

        // System
        getSystemInfo: function () {
            return request('/api/system/info');
        },

        // Places
        getPlaces: function (filters, requestOptions) {
            const qs = buildQueryString(filters);
            return request('/api/places' + qs, requestOptions);
        },

        getPlaceById: function (id) {
            return request('/api/places/' + encodeURIComponent(id));
        },

        getPlaceFacilities: function (id, requestOptions) {
            return request('/api/places/' + encodeURIComponent(id) + '/facilities', requestOptions);
        },

        // Routes
        calculateRoute: function (routeRequest) {
            return request('/api/routes/calculate', {
                method: 'POST',
                body: routeRequest
            });
        },

        // Authentication
        register: function (payload) {
            return request('/api/auth/register', {
                method: 'POST',
                body: payload
            });
        },

        login: function (payload) {
            return request('/api/auth/login', {
                method: 'POST',
                body: payload
            });
        },

        logout: function () {
            return request('/api/auth/logout', {
                method: 'POST'
            });
        },

        getMe: function () {
            return request('/api/auth/me');
        },

        // Preferences
        getPreferences: function () {
            return request('/api/preferences');
        },

        updatePreferences: function (payload) {
            return request('/api/preferences', {
                method: 'PUT',
                body: payload
            });
        },

        // Barriers
        getBarriers: function () {
            return request('/api/barriers');
        },

        submitBarrier: function (payload) {
            return request('/api/barriers', {
                method: 'POST',
                body: payload
            });
        },

        // Surveys (VOLUNTEER or ADMIN)
        listSurveys: function (status) {
            const qs = buildQueryString({ status: status });
            return request('/api/surveys' + qs);
        },

        submitSurvey: function (payload) {
            return request('/api/surveys', {
                method: 'POST',
                body: payload
            });
        },

        // Admin review (ADMIN only)
        adminListSurveys: function (status) {
            const qs = buildQueryString({ status: status });
            return request('/api/admin/surveys' + qs);
        },

        adminReviewSurvey: function (surveyId, payload) {
            return request('/api/admin/surveys/' + encodeURIComponent(surveyId) + '/review', {
                method: 'POST',
                body: payload
            });
        },

        adminListBarriers: function (status) {
            const qs = buildQueryString({ status: status });
            return request('/api/admin/barriers' + qs);
        },

        adminReviewBarrier: function (barrierId, payload) {
            return request('/api/admin/barriers/' + encodeURIComponent(barrierId) + '/review', {
                method: 'POST',
                body: payload
            });
        }
    };

    global.ApiClient = ApiClient;
})(window);
