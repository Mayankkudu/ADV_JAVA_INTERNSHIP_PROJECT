# AccessAble Mumbai — Frontend Handover (Member 3)

**Project:** AccessAble Mumbai — *Explore Mumbai Without Barriers.*  
**Pilot Area:** Thakur Village, Kandivali East, Mumbai (`19.2059442, 72.8745916`)  
**Branch:** `feature/frontend-map` (created from `feature/backend-foundation`)

---

## 1. Frontend Architecture

The frontend is built with **plain HTML5, CSS3, and vanilla JavaScript (ES6+)** served directly by Spring Boot 3.4.1 from `accessable-web/src/main/resources/static/`. No Node.js build step, npm dependency, or external JS framework is required at runtime.

### Design Principles
- **Authoritative backend contracts:** Every endpoint, HTTP method, request field, and response field matches the Java controllers and DTOs in `accessable-web`.
- **Honest accessibility representation:** All five `AccessibilityStatus` states (`ACCESSIBLE`, `PARTIAL`, `INACCESSIBLE`, `UNKNOWN`, `UNAVAILABLE`) are displayed separately. `UNKNOWN` (unverified) is never treated as `UNAVAILABLE` or `INACCESSIBLE`, and OpenStreetMap base tiles are explicitly marked as geographic context only.
- **No fabricated data:** No dummy places, facilities, ramps, widths, slopes, or routes are hardcoded or synthesized in the browser.
- **Session-cookie security:** Requests use `fetch(..., { credentials: 'same-origin' })`. Passwords are never stored in `localStorage`. CSRF is ignored on `/api/**` per `SecurityConfig.java`.

---

## 2. File Structure

All Member 3 frontend code lives under `accessable-web/src/main/resources/static/`:

- `accessable-web/src/main/resources/static/index.html` — Accessible single-page workspace merged from the original placeholder `index.html`, containing skip links, ARIA tablist/panels, forms, status legend, data-honesty notice, and the `#map` container.
- `accessable-web/src/main/resources/static/css/styles.css` — Responsive layout (desktop split grid + mobile single-column stack), accessible focus styles, 5-state + review status badges, `body.high-contrast`, and `body.large-text` modes.
- `accessable-web/src/main/resources/static/js/config.js` — `window.APP_CONFIG`: pilot center, pilot bounding box (`S=19.200000, W=72.868000, N=19.213000, E=72.881000`), status metadata, route verification metadata, default preferences, and common category/barrier suggestions.
- `accessable-web/src/main/resources/static/js/api.js` — `window.ApiClient` and `ApiError`: centralized same-origin `fetch` wrapper parsing backend `{ error, fields }` responses and mapping 401/403/404/409/network errors.
- `accessable-web/src/main/resources/static/js/map.js` — `window.AccessMap`: Leaflet 1.9.4 + OpenStreetMap controller managing pilot bounds rectangle, color-coded place markers, approved barrier markers, calculated route polylines, and interactive coordinate picking.
- `accessable-web/src/main/resources/static/js/app.js` — Main UI controller coordinating tabs, place search/details, route calculation, optional Web Speech API reading, barrier reporting, user account state, preferences, volunteer surveys, and admin verification queues.

> **Note on old workspace transfer:** Accessing the external old workspace (`C:\Users\kumkum mali\Desktop\ACCESSABLE-MUMBAI`) was blocked by workspace/read permission denial during execution, so the frontend files were built directly inside `ACCESSABLE-MUMBAI-TEAM` by extending and merging with the existing placeholder `index.html`.

---

## 3. Main Frontend Features

1. **Header & Accessibility Controls:** Live backend health indicator (`/api/system/info`), active user/role indicator, and immediate **High Contrast** and **Large Text** toggles.
2. **Explore Places (`Places` tab):** Search by `query` and `category` (`GET /api/places`), inspect empty/error states, view real backend place details (`id`, `name`, `category`, `latitude`, `longitude`, `accessibilityStatus`), and jump straight to route start/destination, barrier reporting, or survey submission.
3. **Accessible Route Planner (`Route` tab):** Select start and destination by **Place**, **Map Click Coordinates**, or **Routing Node ID**, configure route constraints (`stepFree`, `avoidUnknown`, `minWidthCm`, `maxSlopePercent`, `tactileGuidance`, `audibleGuidance`), and inspect `routeFound`, `totalDistanceMeters`, `verificationStatus`, warnings, and step-by-step directions (`POST /api/routes/calculate`).
4. **Barriers (`Barriers` tab):** View published `APPROVED` barriers (`GET /api/barriers`), toggle barrier markers on the map, and submit new barrier reports (`POST /api/barriers`, authenticated) targeting exactly one of `placeId`, `edgeId`, or `nodeId` with map coordinate picking.
5. **Preferences (`Preferences` tab):** Load (`GET /api/preferences`) and save (`PUT /api/preferences`) all 11 backend preference fields when authenticated, or apply session-only UI/routing preferences as a guest.
6. **Account (`Account` tab):** Session-based sign in (`POST /api/auth/login`), registration (`POST /api/auth/register` — minimum 8-char password, always `USER` role server-side), session check (`GET /api/auth/me`), and sign out (`POST /api/auth/logout`).
7. **Volunteer Surveys (`Surveys` tab — `VOLUNTEER` / `ADMIN` only):** Submit `PLACE`, `EDGE`, or `NODE` surveys (`POST /api/surveys`) staged as `PENDING`, and filter/view submitted surveys (`GET /api/surveys`).
8. **Admin Review (`Admin` tab — `ADMIN` only):** Review `PENDING` surveys (`GET /api/admin/surveys`, `POST /api/admin/surveys/{surveyId}/review`) and `PENDING` barriers (`GET /api/admin/barriers`, `POST /api/admin/barriers/{barrierId}/review`) with `APPROVED` / `REJECTED` decisions and review notes.

---

## 4. Map Implementation (`js/map.js`)

- **Library:** Leaflet `1.9.4` + OpenStreetMap tiles (`https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png`).
- **Pilot Center:** `[19.2059442, 72.8745916]` (Leaflet `[lat, lng]` order), default zoom `16`.
- **Pilot Bounding Box:** `[19.200000, 72.868000]` (South-West) to `[19.213000, 72.881000]` (North-East).
- **Layers:**
  - `pilotBoundsLayer`: dashed rectangle showing the Thakur Village pilot boundary + reference marker.
  - `placesLayer`: color-coded `L.circleMarker` markers per `AccessibilityStatus`, with safe DOM-constructed popups (no HTML injection).
  - `barriersLayer`: toggleable orange markers for `APPROVED` barriers.
  - `routeLayer`: polyline rendered from `RouteResult.coordinates` (`[coord.latitude, coord.longitude]`) plus Start/Destination markers.
  - `pickLayer`: temporary pin when picking coordinates from the map for routing or barrier reporting.

---

## 5. Backend APIs Used

| Area | Method & Path | Auth / Role |
|---|---|---|
| System | `GET /api/system/info` | Public |
| Places | `GET /api/places?query=&category=` | Public |
| Places | `GET /api/places/{id}` | Public |
| Routing | `POST /api/routes/calculate` | Public (uses saved prefs if signed in) |
| Auth | `POST /api/auth/register` | Public (assigns `USER`) |
| Auth | `POST /api/auth/login` | Public |
| Auth | `POST /api/auth/logout` | Public |
| Auth | `GET /api/auth/me` | Authenticated (`401` if guest) |
| Preferences | `GET /api/preferences`, `PUT /api/preferences` | Authenticated |
| Barriers | `GET /api/barriers` | Public (`APPROVED` only) |
| Barriers | `POST /api/barriers` | Authenticated |
| Surveys | `GET /api/surveys?status=`, `POST /api/surveys` | `VOLUNTEER` or `ADMIN` |
| Admin | `GET /api/admin/surveys`, `POST /api/admin/surveys/{id}/review` | `ADMIN` |
| Admin | `GET /api/admin/barriers`, `POST /api/admin/barriers/{id}/review` | `ADMIN` |

---

## 6. How to Run the Application

1. **Ensure JDK 21 and MySQL 8 are available:**
   - Java 21 is required for running the Spring Boot app and Mockito-based tests cleanly (note: if the system default `java` is newer, such as JDK 25, set `JAVA_HOME` to JDK 21).
   - Start MySQL 8 and apply `database/schema.sql`.
2. **Configure environment variables (`.env` in repository root or shell variables):**
   Copy `.env.example` to `.env` and fill in your local database credentials:
   - `DB_URL=jdbc:mysql://localhost:3306/accessable_mumbai`
   - `DB_USERNAME=...`
   - `DB_PASSWORD=...`
   - `SERVER_PORT=8080`
3. **Run the Spring Boot web application:**
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
   $env:Path="$env:JAVA_HOME\bin;$env:Path"
   mvn -pl accessable-web spring-boot:run
   ```
4. **Open in browser:**
   `http://localhost:8080/`

---

## 7. Known Limitations

- **Live database dependency:** `application.properties` uses `spring.jpa.hibernate.ddl-auto=validate` and requires a live MySQL 8 schema; without MySQL running, the backend will not start and the map cannot fetch places/routes/barriers.
- **No `GET /api/nodes` or `GET /api/edges` endpoints:** The backend does not expose public listing endpoints for routing graph node IDs or edge IDs, so `EDGE`/`NODE` barrier or survey forms require entering a known `edgeId`/`nodeId` (while `PLACE` targets can be picked directly from loaded places or map selections).
- **Place details scope:** `Place` DTO returns `id`, `name`, `category`, `latitude`, `longitude`, and `accessibilityStatus` only; street addresses and per-facility checklists are not yet exposed by `PlaceController`.
- **Browser verification:** End-to-end live browser testing against a running Spring Boot + MySQL instance remains to be executed once MySQL is configured and running.
