# AccessAble Mumbai — Frontend & Integration Test Report (Member 3)

**Date:** 2027-01-02 (incorporating Dec 31 and Dec 28 historical baselines)
**Branch:** `feature/frontend-map` (commit `c350961` merging `origin/feature/backend-foundation` `25cb096` + Member 3 frontend/a11y fixes)
**Browser:** Microsoft Edge Headless (`Edg/159.0.4402.78` via CDP)
**Operating System:** Windows 11 (`amd64`)
**Viewports & Zoom Tested:** Desktop `1280x900` (100% zoom), Mobile `375x812`, `200%` Zoom Reflow (`640x450` CSS px @ `deviceScaleFactor=2`)

---

## 1. Local Environment & Database State (2027-01-02)

- **JDK:** OpenJDK `21.0.12.1+1` (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`)
- **MySQL:** `8.0.46` on `127.0.0.1:3306` (`accessable_mumbai`)
- **Live Local MySQL Table Counts Observed (Read-Only):**
  - Pre-QA: `places = 62` (`UNKNOWN = 62`, `healthcare=clinic = 1`, `CLINIC = 0`), `facilities = 0`, `place_facilities = 0`, `route_nodes = 0`, `route_edges = 0`, `barriers = 2` (`PENDING`), `survey_submissions = 0`, `users = 3` (`USER = 3`, `VOLUNTEER = 0`, `ADMIN = 0`).
  - Post-QA: `+1 USER` account registered (`qa.m3...@example.com`) and `+1 PENDING` barrier (`#31`) submitted during live QA (`0` `APPROVED` barriers; `0` fabricated places/facilities/routes).
- **Important Integration Note:** While Member 1's commit `25cb096` (`docs/PILOT_DATABASE_IMPORT_REPORT.md`) confirmed `facilities_seed.sql` (20 rows), `osm_pilot_route_graph_import.sql` (637 nodes, 1,420 edges), and `CLINIC` normalization on Member 1's environment, those SQL scripts have **not yet been executed against this workstation's local MySQL instance**. Live DB tests here therefore reflect the honest empty-graph / empty-facilities local state.

---

## 2. Static, Syntax & Maven Regression Checks (Post-Final-Edit)

| Check | Command / Scope | Environment | Result | Evidence |
|---|---|---|---|---|
| JS syntax checks | `node -c` on `config.js`, `api.js`, `map.js`, `app.js` | Node `v24.19.0` | **PASS (4/4)** | Exit code `0`, zero syntax errors after final edits. |
| Static HTML & DOM ID/ARIA check | `static_check.mjs` across `index.html` and `app.js` | Node `v24.19.0` | **PASS** | `158` unique IDs, `0` duplicates, `0` missing `byId()` targets, `0` missing `label[for]`, `0` missing `aria-labelledby`, `0` missing `aria-controls`. |
| Full Maven test suite | `mvn -B -o test` (`accessable-core`, `accessable-web`, `survey-client`) | JDK `21.0.12.1` + MySQL `8.0.46` | **PASS (51/51)** | `accessable-core`: `7` run (`0` fail/error/skip); `accessable-web`: `44` run (`0` fail/error/skip); `survey-client`: `0` tests. (Re-verified after final frontend edits.) |

---

## 3. Live End-to-End Browser & API QA (2027-01-02 on `http://127.0.0.1:8080/`)

*Note: All live browser tests ran in Edge `159.0.4402.78` with `consoleErrors = []`, `pageErrors = []`, and `networkFailures = []`.*

| # | Test Case | Account Role | Viewport / Zoom | Steps & Reproduction | Expected Result | Actual Result | Status |
|---|---|---|---|---|---|---|---|
| 1 | **Map & place search** | Guest | `1280x900`, 100% | Load `/`, verify `/api/system/info`, count markers & list items, search `Thakur` and submit, then click `Reset`. | `Backend Online`, 62 places, 62 circle markers, OSM attribution, search filters cleanly and reset restores 62. | `Backend Online`, `62` list items, `62` circle markers, `Leaflet \| © OpenStreetMap contributors`; search `Thakur` matched `6` items; Reset restored `62`. | **PASS** |
| 2 | **Place details** | Guest | `1280x900`, 100% | Click `Inspect on Map` on first `Thakur` match. | `#place-selected-card` shows place name, `Unknown (Unverified)` badge, coords, and distinct unverified notice. | Showed `DMW Thakur Village - Dimsum Momos Wontons`, `Unknown (Unverified)`, *"Accessibility information is currently unavailable or unverified."* | **PASS** |
| 3 | **Facility empty state (`200 []`)** | Guest | `1280x900`, 100% | Inspect place `#87` / first match and observe `#selected-place-facilities`. | Explicit empty-observation notice without claiming facilities are absent. | Displayed *"No facility observations recorded for this place. This means observations have not been logged yet, not that facilities are absent."* | **PASS** |
| 4 | **Facility populated state** | Guest | `1280x900`, 100% | Attempt live DB check (`place_facilities = 0`). | Render genuine facility observations from DB. | Local DB `place_facilities = 0` (`facilities = 0`); verified via Controlled Fixture below (Section 4). | **BLOCKED** (Live DB) |
| 5 | **Route verified state** | Guest | `1280x900`, 100% | Attempt live DB route with verified segments. | Verified route from DB. | Local DB `route_nodes = 0`, `route_edges = 0` (and staged graph is `100% UNKNOWN`); verified via Controlled Fixture below. | **BLOCKED** (Live DB) |
| 6 | **Route unverified state** | Guest | `1280x900`, 100% | Attempt live DB route across `UNKNOWN` edges. | `UNVERIFIED` route with warnings & dashed polyline. | Local DB `route_nodes = 0`, `route_edges = 0`; verified via Controlled Fixture below (Section 4). | **BLOCKED** (Live DB) |
| 7 | **No-route state (empty graph + coord validation)** | Guest | `1280x900`, 100% | On Route tab (`coords` mode): submit blank coords, then `lat=95`, then valid coords `19.2059, 72.8746` -> `19.207, 72.875`. | Blank & `lat=95` rejected client-side; valid coords return `routeFound=false`, `NO_ROUTE` badge, empty-graph message. | Blank rejected (*"Please enter or pick both start latitude and longitude."*), `lat=95` rejected, valid coords showed `No Route Found` & *"No accessible route available because the pedestrian routing graph is empty."* | **PASS** |
| 8 | **User registration & authentication** | Guest -> `USER` -> Guest | `1280x900`, 100% | Verify guest `GET /api/auth/me` (`204`), register `USER`, sign out, attempt invalid login (`invalid@example.com`). | `204` guest; `USER` session established; logout resets to `Guest`; invalid login returns `401`. | `/api/auth/me`=`204`; registered `QA Member Three (USER)`; logout -> `Guest`; invalid login -> *"Invalid email or password"*. | **PASS** |
| 9 | **Preferences persistence & guest mode** | `USER` | `1280x900`, 100% | Enable `avoidUnknown`, `minWidthCm=120`, `highContrast`, `largeText`; save via `PUT /api/preferences`; reload page; inspect `localStorage`. | Saved values & UI modes restore across reload; `localStorage.length === 0`. | Reload restored `QA Member Three (USER)`, `highContrast=true`, `largeText=true`, `avoidUnknown=true`, `minWidth="120"`, `localStorageLength=0`. | **PASS** |
| 10 | **Barrier submission (`PENDING`) & public hiding** | `USER` | `1280x900`, 100% | Submit `BROKEN_FOOTPATH` targeting `placeId` with valid coords; query `GET /api/barriers`. | Barrier created as `PENDING` and excluded from public `GET /api/barriers`. | *"Barrier report #31 submitted with status PENDING..."*; `GET /api/barriers` returned `0` items. | **PASS** |
| 11 | **Volunteer survey workflow** | `VOLUNTEER` (missing) | N/A | Check `users` table for `VOLUNTEER` account and test `USER` `403` denial on `POST /api/surveys`. | Authenticated `VOLUNTEER` submits `PLACE`/`EDGE`/`NODE` survey; `USER` receives `403`. | `USER` received `403` on `POST /api/surveys`. Live `VOLUNTEER` workflow **NOT TESTED / BLOCKED** (`0 VOLUNTEER` accounts in DB; `route_nodes`/`route_edges` empty). | **NOT TESTED / BLOCKED** |
| 12 | **Admin review workflow** | `ADMIN` (missing) | N/A | Check `users` table for `ADMIN` account and test `USER` `403` denial on `/api/admin/**`. | Authenticated `ADMIN` approves/rejects queues; `USER` receives `403`. | `USER` received `403` on `GET /api/admin/surveys` and `GET /api/admin/barriers`. Live `ADMIN` workflow **NOT TESTED / BLOCKED** (`0 ADMIN` accounts in DB). | **NOT TESTED / BLOCKED** |
| 13 | **Keyboard accessibility & DOM ARIA** | Guest | `1280x900`, 100% | Focus `#tab-btn-places`, press `ArrowRight`, `End`, `Home`; trigger `#pick-start-map-btn`, press `Escape`; inspect inputs/buttons/headings. | Roving tabindex updates, `Escape` closes pick mode and returns focus to trigger button, `0` unlabelled inputs/unnamed buttons. | `ArrowRight`->`tab-btn-route`, `End`->`tab-btn-account`, `Home`->`tab-btn-places`; `Escape` closed pick bar and returned focus to `pick-start-map-btn`; `59/59` inputs labelled, `96/96` buttons named, `1` `<h1>`. | **PASS** |
| 14 | **Screen-reader testing (NVDA)** | Guest | Windows 11 | Check for `nvda.exe` installation. | Run manual NVDA speech walkthrough if installed. | `nvda.exe` is **not installed** on this Windows host (`C:\Program Files (x86)\NVDA\nvda.exe` and `C:\Program Files\NVDA\nvda.exe` both absent). Automated ARIA live regions (`role="alert"`/`status`), labels, and focus checks passed; live NVDA walkthrough remains unexecuted. | **NOT TESTED** |
| 15 | **Mobile layout (`375x812`)** | Guest | `375x812`, `dpr=2` | Emulate mobile viewport, trigger resize, verify overflow and inspect screenshot. | `scrollWidth <= clientWidth`, single-column stack, usable controls. | `scrollWidth = 375`, `clientWidth = 375` (`noOverflow: true`), clean single-column stack verified in screenshot `05_mobile_375x812.png`. | **PASS** |
| 16 | **200% zoom reflow (`640x450`)** | Guest | `640x450`, `dpr=2` | Emulate 200% zoom reflow (`640px` CSS width), trigger resize, verify overflow. | `scrollWidth <= clientWidth`, no clipped controls or horizontal scroll. | `scrollWidth = 625`, `clientWidth = 625` (`noOverflow: true`). | **PASS** |
| 17 | **High Contrast mode** | Guest | `1280x900`, 100% | Click `#toggle-contrast-btn`, verify computed styles & screenshot. | Black background, white foreground, distinct non-color badge borders (`dashed` unknown, `dotted` partial). | `bodyBg = rgb(0, 0, 0)`, `bodyColor = rgb(255, 255, 255)`, verified in screenshot `04_high_contrast_large_text.png`. | **PASS** |
| 18 | **Large Text mode** | Guest | `1280x900`, 100% | Click `#toggle-large-text-btn`, verify root font size & screenshot. | `html.large-text` sets root font size to `19px` without layout overlap. | `htmlFontSize = 19px`, verified in screenshot `04_high_contrast_large_text.png`. | **PASS** |

---

## 4. Controlled Browser Fixture Verification (Non-Live DB Data)

> **Transparency Notice:** Because local MySQL currently has `0` `place_facilities` rows, `0` `route_nodes`, and `0` `route_edges`, the checks below used CDP `Fetch` interception in Edge `159.0.4402.78` to verify frontend rendering and race guards. They verify UI behavior only, **not** live DB population.

| Test Case | Fixture Trigger | Actual Observed Output | Status |
|---|---|---|---|
| **Search race-condition guard** | Delayed `SLOW` query (600ms) followed immediately by `FAST` query | `SLOW` aborted; list displayed only `["FAST FRESH PLACE"]`. | **PASS (Controlled Fixture)** |
| **All 5 Place accessibility statuses** | Intercepted `GET /api/places` with `ACCESSIBLE`, `PARTIAL`, `INACCESSIBLE`, `UNKNOWN`, `UNAVAILABLE` | Rendered all 5 distinct labels (`Accessible`, `Partial`, `Inaccessible`, `Unknown`, `Unavailable`) and markers. | **PASS (Controlled Fixture)** |
| **All 5 Facility statuses + measurements** | Intercepted `/facilities` with `YES`, `PARTIAL` (`8.2 percent_slope`), `UNAVAILABLE`, `NO`, `UNKNOWN` | Rendered all 5 distinct text+badge labels (`YES — Available`, `PARTIAL — Partially Available`, `UNAVAILABLE — Out of Service`, `NO — Not Available`, `UNKNOWN — Unverified`) + `Measured value: 8.2 percent_slope` + formatted IST timestamps. | **PASS (Controlled Fixture)** |
| **Facility `404` / error state** | Intercepted `/facilities` with HTTP `404 {"error":"Place not found"}` | Rendered `<div class="feedback-box error" role="alert">Facility observations could not be loaded: Place not found</div>`. | **PASS (Controlled Fixture)** |
| **Populated `UNVERIFIED` route + Web Speech** | Intercepted `/api/routes/calculate` (`142.5 m`, `UNVERIFIED`, 3 steps, warning) + mocked `speechSynthesis` | Rendered dashed blue polyline, `Unverified Route` badge, prominent `#route-verification-alert` banner (*"UNVERIFIED ROUTE: Pedestrian segments along this path have not been verified..."*), 3 directions; Start enabled Stop (`Restart Reading`), Stop cancelled speech & announced status. | **PASS (Controlled Fixture)** |

---

## 5. Captured Screenshot Evidence (Artifacts Directory)

Screenshots captured during the 2027-01-02 Edge `159.0.4402.78` QA run (`C:\Users\kumkum mali\.gemini\antigravity\brain\d234f99a-0ce0-4cd6-b15c-c378cca6b780\screenshots\`):
1. `01_desktop_map_places.png` — Live desktop (`1280x900`) map, 62 places, OSM attribution, 5-status legend.
2. `02_place_details_empty_facilities.png` — Live place search (`Thakur`), selected details card, and honest `200 []` facility empty message.
3. `03_live_empty_graph_no_route.png` — Live empty-graph `NO_ROUTE` explanation.
4. `04_high_contrast_large_text.png` — High Contrast (`#000`/`#fff`, dashed/dotted badge borders) + Large Text (`19px`).
5. `05_mobile_375x812.png` — Mobile `375x812` responsive single-column stack (`noOverflow: true`).
6. `06_zoom_200_percent.png` — 200% zoom reflow (`640x450` CSS px, `noOverflow: true`).
7. `07_fixture_five_statuses_facilities.png` — Controlled fixture showing all 5 place & facility statuses.
8. `08_fixture_unverified_route.png` — Controlled fixture showing dashed `UNVERIFIED` route polyline & map popup.

---

## 6. Remaining Blockers & Team Action Required

| Blocker / Pending Item | Severity | Owner | Required Action |
|---|---|---|---|
| Local workstation MySQL lacks Member 1's SQL imports (`facilities_seed.sql`, `osm_pilot_route_graph_import.sql`, `CLINIC` update) | High | Member 1 / Team | After backing up local MySQL, run Member 1's committed SQL scripts locally and verify `facilities=20`, `route_nodes=637`, `route_edges=1420`, `CLINIC=1` before live route/CLINIC UI sign-off on this host. |
| No `VOLUNTEER` or `ADMIN` accounts in MySQL `users` (`0` rows each) | High | Member 1 / Member 2 | Provision dedicated `VOLUNTEER` and `ADMIN` test accounts (without weakening public `/api/auth/register`) so Member 3 can execute live volunteer survey and admin review QA. |
| No live `place_facilities` or verified route observations exist | Medium | Member 1 / Member 2 | Expected until a `VOLUNTEER` submits and an `ADMIN` approves real observations. |
| Manual Windows NVDA screen-reader walkthrough (`nvda.exe` absent) | Medium | Member 3 (Manual) | Run a manual NVDA speech walkthrough on a Windows machine with NVDA installed. |
