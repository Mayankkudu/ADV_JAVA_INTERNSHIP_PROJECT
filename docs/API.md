# AccessAble Mumbai — API Contract

> Authoritative contract matching the implemented controllers, DTOs, `SecurityConfig`, and `ApiExceptionHandler` in `accessable-web`.

## Authentication, Session & Error Conventions

- **Session / Cookie Auth:** `POST /api/auth/register` and `POST /api/auth/login` establish a server-side `HttpSession` (`JSESSIONID`, `HttpOnly`). Browser clients on the same origin (`http://localhost:8080/`) must send requests with `credentials: 'same-origin'`.
- **CSRF Policy:** CSRF protection is ignored for `/api/**` (`SecurityConfig`) so same-origin `fetch()` and REST clients work without a separate CSRF token header while non-API endpoints retain CSRF protection.
- **CORS:** Same-origin by default (no wildcard `Access-Control-Allow-Origin` with credentials).
- **Roles:** `USER`, `VOLUNTEER`, `ADMIN`. Self-registration (`POST /api/auth/register`) always assigns `USER` on the server; any client-supplied `role` or `userId` is ignored.
- **Standard Error JSON (`ApiExceptionHandler`):**
  - Validation error (`400 Bad Request`):
    ```json
    {
      "error": "Validation failed",
      "fields": {
        "email": "Email must be valid"
      }
    }
    ```
  - Domain / auth errors (`400`, `401`, `403`, `404`, `409`):
    ```json
    {
      "error": "Human-readable error message"
    }
    ```

---

## Endpoint Summary

| Method | Path | Auth / Role | Purpose |
|---|---|---|---|
| `GET` | `/api/system/info` | Public | Backend diagnostic smoke-test metadata |
| `GET` | `/actuator/health` | Public | Spring Boot health status (`{"status":"UP"}`) |
| `GET` | `/api/places` | Public | List/search places via `?query=&category=` |
| `GET` | `/api/places/{id}` | Public | Read a single place by numeric ID |
| `GET` | `/api/places/{id}/facilities` | Public | Read observed accessibility facilities for a place (`200 []` when none) |
| `POST` | `/api/auth/register` | Public | Register a `USER` account and start session |
| `POST` | `/api/auth/login` | Public | Authenticate with email/password and start session |
| `POST` | `/api/auth/logout` | Public | Invalidate current session (`204 No Content`) |
| `GET` | `/api/auth/me` | Public (guest-safe) | Return current user (`200`) or `204 No Content` if guest |
| `GET` | `/api/preferences` | Authenticated | Read authenticated user's own preferences |
| `PUT` | `/api/preferences` | Authenticated | Update authenticated user's own preferences |
| `GET` | `/api/barriers` | Public | List `APPROVED` barrier reports only |
| `POST` | `/api/barriers` | Authenticated | Submit a `PENDING` barrier report (exact-one target) |
| `POST` | `/api/surveys` | `VOLUNTEER` or `ADMIN` | Submit a `PENDING` survey (exact-one target) |
| `GET` | `/api/surveys` | `VOLUNTEER` or `ADMIN` | List own surveys (`VOLUNTEER`) or all (`ADMIN`), optional `?status=` |
| `GET` | `/api/admin/surveys` | `ADMIN` | List surveys for admin review, optional `?status=` |
| `POST` | `/api/admin/surveys/{surveyId}/review` | `ADMIN` | Approve or reject a `PENDING` survey transactionally |
| `GET` | `/api/admin/barriers` | `ADMIN` | List barriers for admin review, optional `?status=` |
| `POST` | `/api/admin/barriers/{barrierId}/review` | `ADMIN` | Approve or reject a `PENDING` barrier transactionally |
| `POST` | `/api/routes/calculate` | Public (uses saved prefs if signed in) | Calculate accessible pedestrian route via Dijkstra |

> **Contract Mismatch Note:** Older draft docs listed `GET /api/places/search`. That route is **not** implemented; place search uses `GET /api/places?query=&category=`.

---

## 1. System & Health

### `GET /api/system/info`
- **Auth:** Public
- **Response (`200 OK`):**
```json
{
  "project": "AccessAble Mumbai",
  "pilotArea": "Thakur Village, Kandivali East",
  "status": "backend-foundation-ready"
}
```

---

## 2. Places (`PlaceController`, `Place`)

> `UNKNOWN` is never coerced to `UNAVAILABLE` or `INACCESSIBLE`. OpenStreetMap imports remain `UNKNOWN` until an admin approves verified observations.

### `GET /api/places`
- **Auth:** Public
- **Query params (optional):**
  - `query` — case-insensitive substring match on `name` (blank treated as unset)
  - `category` — case-insensitive exact match on `category` (blank treated as unset)
- **Response (`200 OK`):** JSON array of `Place` records sorted by `name ASC, placeId ASC`:
```json
[
  {
    "id": 1,
    "name": "Thakur Village Garden",
    "category": "PARK",
    "latitude": 19.2071,
    "longitude": 72.8752,
    "accessibilityStatus": "UNKNOWN"
  }
]
```

### `GET /api/places/{id}`
- **Auth:** Public
- **Status Codes:** `200 OK` with `Place` JSON; `404 Not Found` if missing or `id <= 0`.

### `GET /api/places/{id}/facilities`
- **Auth:** Public
- **Status Codes:** `200 OK` with JSON array of `PlaceFacilityResponse` (returns `[]` when the place exists with no recorded facility rows); `404 Not Found` if the place is missing or `id <= 0`.
- **Facility `status` enum (preserved distinctly):** `YES`, `NO`, `UNKNOWN`, `PARTIAL`, `UNAVAILABLE`.
```json
[
  {
    "placeId": 1,
    "facilityId": 3,
    "facilityName": "Wheelchair Ramp",
    "category": "MOBILITY",
    "description": "Step-free entrance ramp",
    "status": "PARTIAL",
    "measuredValue": 8.20,
    "unit": "percent_slope",
    "observedAt": "2026-12-26T10:00:00Z",
    "sourceSurveyId": null
  }
]
```

---

## 3. Authentication (`AuthController`)

### `POST /api/auth/register`
- **Auth:** Public
- **Request (`RegisterRequest`):**
  - `name`: required, non-blank, `2..120` chars
  - `email`: required, valid email, max `255` chars
  - `password`: required, `8..72` chars
```json
{
  "name": "Asha Patel",
  "email": "asha@example.com",
  "password": "StrongPassword123"
}
```
- **Response (`201 Created`, `AuthUserResponse`):** sets session cookie; `role` is always `"USER"`; never returns `passwordHash`.
```json
{
  "userId": 10,
  "name": "Asha Patel",
  "email": "asha@example.com",
  "role": "USER"
}
```
- **Errors:** `400 Bad Request` (validation), `409 Conflict` (duplicate email, case-insensitive).

### `POST /api/auth/login`
- **Auth:** Public
- **Request (`LoginRequest`):** `{ "email": "...", "password": "..." }`
- **Response (`200 OK`, `AuthUserResponse`):** sets session cookie (`JSESSIONID`).
- **Errors:** `400 Bad Request` (validation), `401 Unauthorized` (`{"error":"Invalid email or password"}`).

### `GET /api/auth/me`
- **Auth:** Public (`permitAll` so guest page loads do not trigger `401` console noise)
- **Response (`200 OK`, `AuthUserResponse`):** `{ "userId", "name", "email", "role" }` when signed in.
- **Response (`204 No Content`):** empty body when anonymous/guest.

### `POST /api/auth/logout`
- **Auth:** Public
- **Response (`204 No Content`):** clears security context and invalidates HTTP session.

---

## 4. Preferences (`PreferencesController`)

Strictly scoped to the authenticated principal's own `userId` (any client-supplied `userId` is ignored).

### `GET /api/preferences`
- **Auth:** Authenticated (`401` if anonymous)
- **Response (`200 OK`, `PreferencesResponse`):**
```json
{
  "userId": 10,
  "stepFree": true,
  "avoidUnknown": false,
  "minWidthCm": null,
  "maxSlopePercent": null,
  "voiceAssistance": false,
  "tactileGuidance": false,
  "audibleGuidance": false,
  "highContrast": false,
  "largeText": false,
  "visualGuidance": false,
  "vibrationGuidance": false
}
```

### `PUT /api/preferences`
- **Auth:** Authenticated (`401` if anonymous)
- **Request (`PreferencesUpdateRequest`):**
  - `minWidthCm`: nullable, `0.00..9999.99`
  - `maxSlopePercent`: nullable, `0.00..100.00`
  - Optional booleans (`stepFree`, `avoidUnknown`, `voiceAssistance`, `tactileGuidance`, `audibleGuidance`, `highContrast`, `largeText`, `visualGuidance`, `vibrationGuidance`); omitted (`null`) booleans retain existing values, while `minWidthCm`/`maxSlopePercent` are updated directly (pass `null` to clear).
- **Response (`200 OK`, `PreferencesResponse`)**, or `400 Bad Request` on invalid numeric range.

---

## 5. Barriers (`BarrierController`, `AdminReviewController`)

### `GET /api/barriers`
- **Auth:** Public
- **Response (`200 OK`):** JSON array of `BarrierResponse` with `status == "APPROVED"` only:
```json
[
  {
    "barrierId": 4,
    "userId": 10,
    "placeId": 1,
    "edgeId": null,
    "nodeId": null,
    "barrierType": "BLOCKED_SIDEWALK",
    "description": "Construction debris blocking ramp",
    "latitude": 19.2059,
    "longitude": 72.8745,
    "status": "APPROVED",
    "reportedAt": "2026-12-25T06:00:00Z"
  }
]
```

### `POST /api/barriers`
- **Auth:** Authenticated (`401` if anonymous)
- **Request (`BarrierSubmissionRequest`):**
  - `barrierType`: required, max `100` chars
  - `description`: required, max `1000` chars
  - `latitude`: required, `-90.0000000..90.0000000`
  - `longitude`: required, `-180.0000000..180.0000000`
  - **Exact-one target rule:** exactly one of `placeId`, `edgeId`, or `nodeId` must be non-null and exist in the database.
- **Response (`201 Created`, `BarrierResponse`):** `status` is always `"PENDING"` and `userId` is set from the authenticated session.
- **Errors:** `400 Bad Request` (validation or zero/multiple targets), `404 Not Found` (referenced target ID missing).

### `GET /api/admin/barriers?status=`
- **Auth:** `ADMIN` (`401` if anonymous, `403` if `USER`/`VOLUNTEER`)
- **Query param (optional):** `status` in `PENDING | APPROVED | REJECTED`

### `POST /api/admin/barriers/{barrierId}/review`
- **Auth:** `ADMIN` (`401`/`403` otherwise)
- **Request (`ReviewRequest`):** `{ "decision": "APPROVED" | "REJECTED", "notes": "optional <=1000 chars" }`
- **Behavior:** Single `@Transactional` workflow creating a `verifications` row, updating `barriers.status`, and writing `audit_logs`.
- **Errors:** `404 Not Found`, `409 Conflict` (already reviewed).

---

## 6. Volunteer Surveys (`SurveyController`, `AdminReviewController`)

### `POST /api/surveys`
- **Auth:** `VOLUNTEER` or `ADMIN` (`401` if anonymous, `403` if `USER`)
- **Request (`SurveySubmissionRequest`):**
  - `surveyType`: required (`PLACE`, `EDGE`, or `NODE`)
  - **Exact-one target rule:** must set **only** the ID matching `surveyType` (`placeId` for `PLACE`, `edgeId` for `EDGE`, `nodeId` for `NODE`).
  - `payload`: required non-empty JSON object (validated for `accessibilityStatus`/`overallAccessibilityStatus` enum, non-negative `widthCm`, and `slopePercent` in `[0, 100]` for `EDGE`).
```json
{
  "surveyType": "PLACE",
  "placeId": 1,
  "payload": {
    "overallAccessibilityStatus": "ACCESSIBLE"
  }
}
```
- **Response (`201 Created`, `SurveyResponse`):** `status` is always `"PENDING"`; live `places`/`route_edges`/`route_nodes` tables are not mutated until `ADMIN` approval.
- **Errors:** `400 Bad Request` (validation/target mismatch/invalid payload), `404 Not Found` (target ID missing).

### `GET /api/surveys?status=`
- **Auth:** `VOLUNTEER` (returns own submissions) or `ADMIN` (returns all). Optional `status` (`PENDING | APPROVED | REJECTED`).

### `GET /api/admin/surveys?status=`
- **Auth:** `ADMIN` (`401`/`403` otherwise)

### `POST /api/admin/surveys/{surveyId}/review`
- **Auth:** `ADMIN` (`401`/`403` otherwise)
- **Request (`ReviewRequest`):** `{ "decision": "APPROVED" | "REJECTED", "notes": "optional <=1000 chars" }`
- **Behavior:** Single `@Transactional` workflow updating `survey_submissions`, applying approved payload to the target (`places`, `route_edges` + `source_survey_id`/`observed_at`, or `route_nodes`), and writing `audit_logs`.
- **Errors:** `404 Not Found`, `409 Conflict` (already reviewed).

---

## 7. Route Calculation (`RouteController`, `DijkstraRouter`)

> See [ROUTE_GRAPH_IMPORT_CONTRACT.md](ROUTE_GRAPH_IMPORT_CONTRACT.md) for the `route_nodes` / `route_edges` import specification.

### `POST /api/routes/calculate`
- **Auth:** Public (if signed in, defaults are loaded from saved `preferences` and merged with request overrides; if anonymous, defaults to `stepFree=true`, `avoidUnknown=false`, `minWidthCm=null`, `maxSlopePercent=null`, `tactileGuidance=false`, `audibleGuidance=false`).
- **Request (`RouteCalculationRequest`):**
  - Start and destination each accept one of:
    1. `startNodeId` / `endNodeId`
    2. `startPlaceId` / `endPlaceId` (resolves `entrance_node_id` or nearest `route_nodes` record)
    3. `startLatitude` + `startLongitude` / `endLatitude` + `endLongitude` (must supply **both** lat and lon; `[-90,90]` / `[-180,180]`)
  - Optional constraint overrides: `stepFree`, `avoidUnknown`, `minWidthCm` (`>= 0`), `maxSlopePercent` (`0..100`), `tactileGuidance`, `audibleGuidance`.
```json
{
  "startPlaceId": 1,
  "endPlaceId": 2,
  "stepFree": true,
  "avoidUnknown": false,
  "minWidthCm": 120.0,
  "maxSlopePercent": 8.0
}
```
- **Response (`200 OK`, `RouteResult`):**
  - Valid route (`routeFound: true`):
    ```json
    {
      "routeFound": true,
      "totalDistanceMeters": 75.0,
      "nodeIds": [1, 2, 3],
      "edgeIds": [10, 11],
      "coordinates": [
        { "latitude": 19.205, "longitude": 72.874 },
        { "latitude": 19.2055, "longitude": 72.8743 },
        { "latitude": 19.206, "longitude": 72.8746 }
      ],
      "directions": [
        "Start (Thakur Village Main Gate) [audible crossing signal, traffic signal, tactile warning paving].",
        "Proceed 40.0 m along paved to node 2 (Signalized Crossing) [audible crossing signal, traffic signal, tactile warning paving]."
      ],
      "warnings": [],
      "verificationStatus": "VERIFIED",
      "message": "Route calculated successfully."
    }
    ```
  - No route / empty graph (`routeFound: false`):
    ```json
    {
      "routeFound": false,
      "totalDistanceMeters": 0.0,
      "nodeIds": [],
      "edgeIds": [],
      "coordinates": [],
      "directions": [],
      "warnings": ["No routing graph nodes are currently loaded in the database."],
      "verificationStatus": "NO_ROUTE",
      "message": "No accessible route found matching the selected preferences."
    }
    ```
- **Verification statuses:** `VERIFIED`, `PARTIALLY_VERIFIED`, `UNVERIFIED`, `NO_ROUTE`.
- **Empty graph behavior:** If `route_nodes` is empty, valid `nodeId`/`placeId`/coordinate requests return `200 OK` with `routeFound: false`, `verificationStatus: "NO_ROUTE"`, and empty `coordinates`/`directions` (never a fabricated route).
- **Errors:** `400 Bad Request` (missing endpoint, incomplete lat/lon pair where only one of latitude/longitude is provided, or out-of-range constraints), `404 Not Found` (unknown explicit `nodeId` when graph is non-empty, or unknown `placeId`).
