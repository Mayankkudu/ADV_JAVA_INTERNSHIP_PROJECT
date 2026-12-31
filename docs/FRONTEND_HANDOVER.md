# AccessAble Mumbai — Frontend Handover (Member 3)

**Project:** AccessAble Mumbai — *Explore Mumbai Without Barriers.*
**Pilot Area:** Thakur Village, Kandivali East, Mumbai (`19.2059442, 72.8745916`)
**Branch:** `feature/frontend-map` (rebased/merged cleanly with `feature/backend-foundation` through `36db824`)
**Last Updated:** 2026-12-31

---

## 1. Frontend Architecture

The frontend is built with **plain HTML5, CSS3, and vanilla JavaScript (ES6+)** served directly by Spring Boot 3.4.1 from `accessable-web/src/main/resources/static/`. No Node.js build step, npm dependency, or external JS framework is required at runtime.

### Design Principles
- **Authoritative backend contracts:** Every endpoint, HTTP method, request field, and response field matches the Java controllers and DTOs documented in `docs/API.md`.
- **Honest accessibility representation:** All five `AccessibilityStatus` states (`ACCESSIBLE`, `PARTIAL`, `INACCESSIBLE`, `UNKNOWN`, `UNAVAILABLE`) and all five facility observation statuses (`YES`, `NO`, `UNKNOWN`, `PARTIAL`, `UNAVAILABLE`) are displayed distinctly with explicit text labels—never color alone. `UNKNOWN` (unverified) is never coerced into `UNAVAILABLE` or `INACCESSIBLE`.
- **No fabricated data:** No dummy places, facilities, ramps, widths, slopes, or routes are hardcoded or synthesized in the browser. An empty `[]` facilities array is explicitly explained as *"No facility observations recorded for this place"*, not that facilities do not exist.
- **Session-cookie security:** Requests use `fetch(..., { credentials: 'same-origin' })`. Passwords and session tokens are never stored in `localStorage` or `sessionStorage`. CSRF is ignored on `/api/**` per `SecurityConfig.java`.

---

## 2. File Structure

All Member 3 frontend code lives under `accessable-web/src/main/resources/static/`:

- `accessable-web/src/main/resources/static/index.html` — Semantic single-page workspace (`header`, `main`, `aside`, `nav[role="tablist"]`, `section[role="tabpanel"]`, `footer`), skip link, `<fieldset>`/`<legend>` form groupings, Web Speech Start/Stop controls, ARIA live regions (`#place-selection-announcer`, `#places-count-label`, `#selected-place-facilities`, `#route-speech-status`, alert banners), status legend, data-honesty notice, and `#map`.
- `accessable-web/src/main/resources/static/css/styles.css` — Responsive split grid + mobile single-column stack, `.sr-only` utility, 5-state place and facility status badges (`.facility-list`, `.facility-item`, `.facility-status`), `body.high-contrast` (including Leaflet popup contrast overrides), and `html.large-text`.
- `accessable-web/src/main/resources/static/css/day3-accessibility.css` — Visible keyboard focus outlines, skip-link styling, 44px tab/control sizing, tablet/mobile/380px breakpoints, `html.large-text` alignment (`--font-base: 19px`), and `prefers-reduced-motion` support.
- `accessable-web/src/main/resources/static/js/config.js` — `window.APP_CONFIG`: pilot center, pilot bounding box (`S=19.200000, W=72.868000, N=19.213000, E=72.881000`), `ACCESSIBILITY_STATUSES`, `ROUTE_VERIFICATION_STATUSES`, `FACILITY_STATUSES` (`YES`, `NO`, `UNKNOWN`, `PARTIAL`, `UNAVAILABLE`), `DEFAULT_PREFERENCES`, `COMMON_CATEGORIES` (including `CLINIC`), and `COMMON_BARRIER_TYPES`.
- `accessable-web/src/main/resources/static/js/api.js` — `window.ApiClient` and `ApiError`: centralized same-origin `fetch` wrapper with `AbortController` `signal` support, `204 No Content` handling, and `{ error, fields }` error parsing.
- `accessable-web/src/main/resources/static/js/map.js` — `window.AccessMap`: Leaflet 1.9.4 + OpenStreetMap controller with strict `isValidCoordinate(lat, lng)` (`-90..90`, `-180..180`, rejecting null/blank/NaN), pilot bounds rectangle, color-coded place markers, toggleable approved barrier markers, calculated route polylines (rendered only when `routeFound === true`), and coordinate picking.
- `accessable-web/src/main/resources/static/js/app.js` — Main UI controller coordinating roving-tabindex keyboard tablist (`ArrowLeft`/`ArrowRight`/`Home`/`End`), debounced race-safe place search (`AbortController` + `placesRequestId`), facility observation rendering (`facilityRequestId` race guard, 5-status badges, measurements, timestamps), coordinate/range validation (`parseCoordinatePair`), Web Speech Start/Stop controls (`speakDirections` / `stopSpeakingDirections`), barrier submission (`PENDING`), preferences persistence (`GET`/`PUT /api/preferences`), authentication, volunteer surveys, and admin review queues.
- `accessable-web/src/main/resources/static/assets/favicon.svg` — Application SVG icon.

---

## 3. Main Frontend Features

1. **Header & Accessibility Controls:** Live backend health indicator (`/api/system/info`), active user/role indicator, and immediate **High Contrast** and **Large Text** toggles.
2. **Explore Places (`Places` tab):** Debounced and form-submitted search by `query` and `category` (`GET /api/places?query=&category=`) protected against stale responses, synchronized map markers and keyboard-accessible place cards (each `"Inspect on Map"` button carries a place-specific `aria-label`), empty-DB `[]` state, and place details (`id`, `name`, `category`, `latitude`, `longitude`, `accessibilityStatus`).
3. **Facility Observations (inside Place Details):** Calls `GET /api/places/{id}/facilities` with loading, empty (`200 []`), error, and populated states. Renders `facilityName`, 5-state text+badge status (`YES`, `NO`, `UNKNOWN`, `PARTIAL`, `UNAVAILABLE`), `category`, `description`, `measuredValue` + `unit`, and formatted `observedAt`.
4. **Accessible Route Planner (`Route` tab):** Select start/destination by **Place**, **Map Click Coordinates**, or **Routing Node ID** with client-side validation rejecting blank/non-numeric/out-of-range coordinates (never coercing blank inputs to `0, 0`). Displays `totalDistanceMeters`, `verificationStatus` badge (`VERIFIED`, `PARTIALLY_VERIFIED`, `UNVERIFIED`, `NO_ROUTE`), warnings, plain-text directions, and optional Web Speech **Read Directions / Stop Reading** controls (plus an explicit notice if `speechSynthesis` is unsupported).
5. **Barriers (`Barriers` tab):** Displays published `APPROVED` barriers (`GET /api/barriers`), toggles barrier markers on the map, and submits new reports (`POST /api/barriers`, authenticated) targeting exactly one of `placeId`, `edgeId`, or `nodeId`, explicitly communicating `PENDING` admin review.
6. **Preferences (`Preferences` tab):** Loads (`GET /api/preferences`) and saves (`PUT /api/preferences`) all 11 backend preference fields when authenticated; restores High Contrast, Large Text, and routing constraints across page reloads.
7. **Account (`Account` tab):** Session-based sign in (`POST /api/auth/login`), registration (`POST /api/auth/register` — minimum 8-char password, server-enforced `USER` role), guest-safe session check (`GET /api/auth/me` returning `204 No Content` when anonymous), and sign out (`POST /api/auth/logout`).
8. **Volunteer Surveys (`Surveys` tab — `VOLUNTEER` / `ADMIN` only):** Submits `PLACE`, `EDGE`, or `NODE` surveys (`POST /api/surveys`) staged as `PENDING` without altering live public place accessibility until `ADMIN` approval, and filters submissions (`GET /api/surveys`).
9. **Admin Review (`Admin` tab — `ADMIN` only):** Reviews `PENDING` surveys (`GET /api/admin/surveys`, `POST /api/admin/surveys/{surveyId}/review`) and `PENDING` barriers (`GET /api/admin/barriers`, `POST /api/admin/barriers/{barrierId}/review`) with accessible per-item notes labels and contextual Approve/Reject button names.

---

## 4. Backend APIs Used

| Area | Method & Path | Auth / Role |
|---|---|---|
| System | `GET /api/system/info` | Public |
| Places | `GET /api/places?query=&category=` | Public |
| Places | `GET /api/places/{id}` | Public |
| Facilities | `GET /api/places/{id}/facilities` | Public (`200 []` when none recorded) |
| Routing | `POST /api/routes/calculate` | Public (uses saved prefs if signed in) |
| Auth | `POST /api/auth/register` | Public (assigns `USER`) |
| Auth | `POST /api/auth/login` | Public |
| Auth | `POST /api/auth/logout` | Public (`204 No Content`) |
| Auth | `GET /api/auth/me` | Public (guest-safe: `200` if signed in, `204 No Content` if guest) |
| Preferences | `GET /api/preferences`, `PUT /api/preferences` | Authenticated (`401` if anonymous) |
| Barriers | `GET /api/barriers` | Public (`APPROVED` only) |
| Barriers | `POST /api/barriers` | Authenticated (`401` if anonymous) |
| Surveys | `GET /api/surveys?status=`, `POST /api/surveys` | `VOLUNTEER` or `ADMIN` |
| Admin | `GET /api/admin/surveys`, `POST /api/admin/surveys/{id}/review` | `ADMIN` |
| Admin | `GET /api/admin/barriers`, `POST /api/admin/barriers/{id}/review` | `ADMIN` |

---

## 5. How to Run the Application

1. **Ensure JDK 21 and MySQL 8.0 are available:**
   - Java 21 is required (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`).
   - MySQL 8.0 (`8.0.46` verified locally) with `database/schema.sql` applied.
2. **Configure `.env` in repository root** (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT=8080`; never commit `.env`).
3. **Run the Spring Boot web application:**
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
   $env:Path="$env:JAVA_HOME\bin;$env:Path"
   mvn -pl accessable-web spring-boot:run
   ```
4. **Open in browser:** `http://localhost:8080/`

---

## 6. Current Limitations & Team Dependencies

- **Database population pending (Member 1 / Member 2):** While `places` holds 62 pilot records (`UNKNOWN`), local MySQL currently has `0` rows in `facilities`, `place_facilities`, `route_nodes`, and `route_edges`, and `healthcare=clinic` is not yet normalized to `CLINIC` in the live `places` rows (`osm_pilot_places_import.sql` / `DATA_QUALITY_AND_SYNC_PLAN.md`).
- **Role test accounts pending:** Local `users` currently contains only `USER` accounts (`0` `VOLUNTEER`, `0` `ADMIN`), blocking live `VOLUNTEER` survey submission and `ADMIN` approval QA until seeded/provisioned by the team.
- **No `GET /api/nodes` or `GET /api/edges` endpoints:** `EDGE`/`NODE` barrier or survey forms require entering a known `edgeId`/`nodeId` (while `PLACE` targets can be selected directly from loaded places).
- **`Place` DTO scope:** `Place` returns `id`, `name`, `category`, `latitude`, `longitude`, and `accessibilityStatus` (no `address` or `source` fields).
- **Manual Windows NVDA check:** `nvda.exe` is not installed in the current Windows environment; automated DOM/ARIA/keyboard checks passed, and live NVDA speech-output verification remains to be executed manually on a machine with NVDA installed.
