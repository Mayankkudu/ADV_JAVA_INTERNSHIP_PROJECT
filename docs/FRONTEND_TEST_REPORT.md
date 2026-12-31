# AccessAble Mumbai — Frontend & Integration Test Report (Member 3)

**Date:** 2026-12-31 (incorporating historical Dec 28 baseline)
**Branch:** `feature/frontend-map` (`36db824` + Member 3 frontend audit fixes)
**Repository:** `ACCESSABLE-MUMBAI-TEAM`

---

## 1. Environment & Database Truth Check (2026-12-31)

- **JDK:** OpenJDK 21.0.12.1+1 (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`)
- **MySQL:** `8.0.46` on `127.0.0.1:3306`
- **Browser Engine Tested:** Microsoft Edge Headless (`msedge.exe` via CDP, `1280x900` desktop, `375x812` mobile, `640x480` 200%-zoom reflow)
- **Live MySQL Table Counts Observed (Read-Only):**
  - `places`: `62` (`UNKNOWN = 62`; `healthcare=clinic = 1`, `CLINIC = 0`)
  - `facilities`: `0` (`database/facilities_seed.sql` not yet imported)
  - `place_facilities`: `0`
  - `route_nodes`: `0`, `route_edges`: `0` (`osm_pilot_route_graph_import.sql` not yet imported)
  - `barriers`: `0` before QA run (`1` `PENDING` barrier created during QA; `0` `APPROVED`)
  - `survey_submissions`: `0`
  - `users`: `USER = 1` before QA (`+1` `USER` registered during QA), `VOLUNTEER = 0`, `ADMIN = 0`

---

## 2. Seven-Item Audit Fixes Verified

| # | Audit Issue | Fix Applied | Verification Result |
|---|---|---|---|
| 1 | Map coordinate validation | Added `parseValidCoordValue` / `isValidCoordinate` (`-90..90`, `-180..180`, rejecting null/blank/NaN) in `js/map.js` across `showPickedPin`, `renderPlaces`, `focusPlace`, `renderBarriers`, and `renderRoute`. | **PASS** (code + `node -c` + live/fixture rendering) |
| 2 | Search race conditions | Added `AbortController` cancellation in `js/api.js` + `placesRequestId` sequence guard and 300ms debounced search in `js/app.js`. | **PASS** (Edge CDP out-of-order `SLOW` vs `FAST` check: `RACE_GUARD_PASS: true`, `slowAborted: true`) |
| 3 | Facility checklist CSS & 5-status badges | Added `.selected-facilities`, `.facility-list`, `.facility-item`, `.facility-status` in `css/styles.css` and `FACILITY_STATUSES` metadata in `js/config.js` + `js/app.js` for `YES`, `NO`, `UNKNOWN`, `PARTIAL`, `UNAVAILABLE` with visible text labels and formatted `observedAt`. | **PASS** (live empty `[]` + controlled 5-status fixture in Edge) |
| 4 | Accessibility & Large Text / High Contrast conflict | Added `ArrowLeft`/`ArrowRight`/`Home`/`End` + roving `tabindex` on tablist, `aria-label` on Inspect/Admin buttons & review notes input, `<fieldset>`/`<legend>` on constraint groups, `.sr-only` `#place-selection-announcer`, High Contrast Leaflet popup CSS, and aligned `html.large-text` (`19px`) across `styles.css` & `day3-accessibility.css`. | **PASS** (DOM audit: `0` unlabelled of 59 inputs, `0` unnamed of 96 buttons, `19px` Large Text, `rgb(0,0,0)` High Contrast, 200% zoom & 375px mobile no overflow) |
| 5 | Route planner blank-coord `0,0` bug | Added `parseCoordinatePair()` in `js/app.js` rejecting blank, non-numeric, and out-of-range coordinates before API submission (plus `handleBarrierSubmit` validation). | **PASS** (live Edge check rejected blank & `lat=95` before any API call) |
| 6 | Web Speech Start/Stop controls | Added `#route-stop-speak-btn`, `#route-speech-status`, `#route-speech-unavailable-note`, `stopSpeakingDirections()`, and `speechSynthesis.cancel()` guards on start/clear/recalculate. | **PASS** (verified Start enables Stop & sets `Restart Reading`; Stop cancels & disables Stop; unavailable state handled) |
| 7 | Frontend documentation sync | Updated `docs/FRONTEND_HANDOVER.md` and `docs/FRONTEND_TEST_REPORT.md` to reflect `/api/auth/me` `204`, facilities integration, actual DB counts, and honest test statuses. | **PASS** |

---

## 3. Build, Static & Maven Test Results

| Check | Command | Environment | Result | Evidence / Notes |
|---|---|---|---|---|
| JS syntax checks | `node -c` on `config.js`, `api.js`, `map.js`, `app.js` | Node `v24.19.0` | **PASS (4/4)** | Exit code `0`, zero syntax errors after final edits. |
| Static HTML & DOM binding check | Node inspection of `index.html` vs `app.js` | Node `v24.19.0` | **PASS** | `157` unique IDs, `0` duplicates, `0` missing `byId()` targets, `0` missing `label[for]` targets. |
| Full Maven test suite (`accessable-core` + `accessable-web`) | `mvn -o test` | JDK `21.0.12.1` + MySQL `8.0.46` | **PASS (51/51)** | `accessable-core`: `7` run, `0` failures, `0` errors, `0` skipped. `accessable-web`: `44` run, `0` failures, `0` errors, `0` skipped. `BUILD SUCCESS`. |
| Historical Dec 28 baseline | Selected JDK 21 tests (`22/22`) & live Dec 28 smoke checks | JDK 21 + MySQL | **PASS (Historical)** | Preserved from Dec 28 report; superseded by full 51/51 JDK 21 run above. |

---

## 4. Live Browser & API QA (2026-12-31 on `http://localhost:8080/`)

| Test Name | Environment | Steps Performed | Expected Result | Actual Result | Status |
|---|---|---|---|---|---|
| Backend health & system info | Spring Boot + MySQL 8.0.46 | `GET /actuator/health`, `GET /api/system/info`, header pill check | `UP` and header shows `Backend Online` | Returned `{"status":"UP"}` and `Backend Online` | **PASS** |
| Map load, 62 markers & OSM attribution | Headless Edge `1280x900` | Navigate to `/`, wait for places & Leaflet layers | 62 markers, 62 list items, OSM attribution visible | `62` list items, `62` circle markers, `© OpenStreetMap contributors` | **PASS** |
| Guest session (`204 No Content`) | Headless Edge | Load `/` unauthenticated | `GET /api/auth/me` returns `204`; header `Guest`; Survey/Admin hidden | HTTP `204`, `Guest` pill, Survey/Admin hidden, `0` console errors | **PASS** |
| Place search & selection | Headless Edge | Search `Thakur`, click `Inspect on Map` | Filtered list + details card + facility request | Matched `6` places; details card showed `DMW Thakur Village...`, `Unknown (Unverified)` | **PASS** |
| Facility empty state (`200 []`) | Headless Edge | Inspect place `#87` / search match | Helpful empty message; never claim facilities absent | Displayed *"No facility observations recorded for this place. This means observations have not been logged yet, not that facilities are absent."* | **PASS** |
| Route & barrier blank/out-of-range coord validation | Headless Edge | Submit blank coords and `lat=95` in Route & Barrier forms | Reject before API request; never convert blank to `0,0` | Rejected with validation alerts; no request sent | **PASS** |
| Empty routing graph `NO_ROUTE` | Headless Edge + `POST /api/routes/calculate` | Submit valid coordinates (`19.2059, 72.8746` -> `19.207, 72.875`) | `routeFound: false`, `NO_ROUTE` badge, empty-graph message | Badge `No Route Found`; *"No accessible route available because the pedestrian routing graph is empty."* | **PASS** |
| Keyboard tablist, Large Text, High Contrast | Headless Edge | Focus Places tab, press `ArrowRight`, toggle Large Text & High Contrast | Route tab activates/focuses; `19px` root font; `#000` bg | `afterArrowRight="tab-btn-route"`, `htmlFontSize="19px"`, `bodyBg="rgb(0, 0, 0)"` | **PASS** |
| Mobile `375px` & `200%` zoom (`640px`) reflow | Headless Edge | Emulate `375x812` mobile and `640x480` 200% zoom | `scrollWidth <= clientWidth` | `true` for both `375px` and `640px` | **PASS** |
| Registration (`USER`) & Preferences reload persistence | Headless Edge + MySQL 8.0.46 | Register `USER`, set `avoidUnknown`, `minWidthCm=120`, `highContrast`, `largeText`, `PUT /api/preferences`, reload page | Session & all saved preferences + UI modes restore; `localStorage` empty | Restored `(USER)`, `highContrast=true`, `largeText=true`, `avoidUnknown=true`, `minWidth="120"`, `localStorageKeys=[]` | **PASS** |
| Barrier submission (`PENDING`) & public hiding | Headless Edge + MySQL 8.0.46 | Submit barrier targeting `placeId=87`, then `GET /api/barriers` | UI confirms `PENDING`; hidden from public `GET /api/barriers` | *"Barrier report #25 submitted with status PENDING..."*; `GET /api/barriers` returned `0` items | **PASS** |
| Non-admin `403` enforcement | Headless Edge (logged in as `USER`) | Fetch `POST /api/surveys`, `GET /api/admin/surveys`, `GET /api/admin/barriers` | All return `403 Forbidden`; Survey/Admin UI hidden | `{surveyPost: 403, adminSurveys: 403, adminBarriers: 403}` | **PASS** |
| Browser console & network errors (full QA run) | Headless Edge | Monitor `Runtime.consoleAPICalled`, `exceptionThrown`, `Network.loadingFailed` | Zero console/page/network errors | `consoleErrors: []`, `pageErrors: []`, `networkFailures: []` | **PASS** |

---

## 5. Controlled Browser Fixture UI Checks (Non-Live DB Data)

> **Important:** Because `route_nodes`, `route_edges`, and `place_facilities` are currently empty (`0` rows) and `healthcare=clinic` is not yet normalized in MySQL, the UI rendering behaviors below were verified in headless Edge using CDP `Fetch` request interception. They prove frontend rendering works, **not** that live DB rows exist.

| Test Name | Steps Performed | Actual Result | Status |
|---|---|---|---|
| Populated route UI (`VERIFIED`, `PARTIALLY_VERIFIED`, `UNVERIFIED`) | Intercepted `/api/routes/calculate` with each `verificationStatus`, coordinates, `totalDistanceMeters`, warnings, directions | Rendered polyline (`65` SVG paths), exact distance (`142.5 m`), distinct status badges, warnings list, turn-by-turn steps, and Speech Start/Stop buttons | **PASS (Controlled Fixture)** |
| Web Speech Start & Stop controls | Mocked `window.speechSynthesis` in Edge, clicked `Read Directions`, then `Stop Reading` | Stop button enabled (`Restart Reading` label) while speaking; clicking Stop cancelled speech and disabled Stop button with polite status announcement | **PASS (Controlled Fixture)** |
| Facility 5-status checklist (`YES`, `NO`, `PARTIAL`, `UNKNOWN`, `UNAVAILABLE`) | Intercepted `/api/places/87/facilities` with 5 rows including `measuredValue`, `unit`, `observedAt` | Rendered all 5 distinct text+badge labels (`YES — Available`, `NO — Not Available`, `PARTIAL — Partially Available`, `UNKNOWN — Unverified`, `UNAVAILABLE — Out of Service`), `8.2 percent_slope`, and formatted `Observed:` timestamp | **PASS (Controlled Fixture)** |
| `CLINIC` category handling | Intercepted `/api/places?category=CLINIC` | Rendered `Sanjeevani Endoscopy Centre` with `CLINIC` category without errors | **PASS (Controlled Fixture)** |
| Empty database `[]` behavior | Intercepted `/api/places` with `[]` | Displayed clear empty state message (`No places matched your search, or no place data has been loaded...`) with `0` console errors | **PASS (Controlled Fixture)** |

---

## 6. Blocked / Remaining Live Integration & Manual NVDA Checks

| Test Item | Status | Exact Blocker / Reason | Owner |
|---|---|---|---|
| Live populated route calculation against DB | **BLOCKED** | `route_nodes` and `route_edges` in local MySQL contain `0` rows (`data/osm/staging/osm_pilot_route_graph_import.sql` has not been imported into MySQL yet). | Member 1 / Member 2 |
| Live populated `place_facilities` rendering against DB | **BLOCKED** | `facilities` (`0` rows) and `place_facilities` (`0` rows) are empty in MySQL (`database/facilities_seed.sql` not yet imported; no verified observations exist). | Member 1 |
| Live `CLINIC` category query against DB | **BLOCKED** | Live DB currently has `0` `CLINIC` rows (`healthcare=clinic = 1` still unnormalized on `Sanjeevani Endoscopy Centre`). | Member 1 |
| Live `VOLUNTEER` survey submission (`PLACE`/`EDGE`/`NODE`) | **BLOCKED** | No `VOLUNTEER` account exists in MySQL `users` (`VOLUNTEER = 0`), and `route_nodes`/`route_edges` are empty (`0` rows for `EDGE`/`NODE` targets). | Member 1 / Member 2 |
| Live `ADMIN` review (`APPROVED`/`REJECTED` barriers & surveys) | **BLOCKED** | No `ADMIN` account exists in MySQL `users` (`ADMIN = 0`). | Member 1 / Member 2 |
| Windows NVDA screen-reader live walkthrough | **NOT TESTED** | `nvda.exe` is not installed on this Windows host; automated DOM/ARIA/keyboard checks passed (`59/59` labelled inputs, `96/96` named buttons, tablist arrows, live regions), and live NVDA speech-output verification must be run manually by Member 3 on a machine with NVDA. | Member 3 (Manual) |

---

## 7. Data Integrity Statement

- No accessibility observations, facilities, routes, or `ADMIN`/`VOLUNTEER` accounts were fabricated.
- All 62 live DB places remain `UNKNOWN`.
- Empty `[]` facility responses remain clearly distinguished from `NO` or `UNAVAILABLE`.
- No formal WCAG certification is claimed.
