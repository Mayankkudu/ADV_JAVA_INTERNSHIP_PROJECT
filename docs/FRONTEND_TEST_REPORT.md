# AccessAble Mumbai — Frontend & Integration Test Report (Member 3)

**Date:** 2026-12-28
**Branch:** `feature/frontend-map`
**Repository:** `ACCESSABLE-MUMBAI-TEAM`

---

## 1. Summary of Executed Checks

| Category | Scope | Result | Notes |
|---|---|---|---|
| JavaScript syntax | `config.js`, `api.js`, `map.js`, `app.js` | **PASSED (4/4)** | Earlier syntax verification passed. After the facilities changes, `api.js` and `app.js` were checked again successfully. |
| Static frontend verification | Asset paths, DOM bindings, map configuration, status values, route fields, responsive CSS | **PASSED (13/13)** | Previously completed; not fully rerun after the latest changes. |
| Maven build | `mvn -pl accessable-web -am clean package -DskipTests` on JDK 21 | **PASSED** | Latest build completed successfully. |
| Selected Maven tests | Selected core and web tests on JDK 21 | **PASSED (22/22)** | Latest run: 0 failures, 0 errors, 0 skipped. |
| Earlier selected Maven test run | Selected tests on JDK 21 | **PASSED (28/28)** | Historical December 26 result; a different test selection/run. |
| Full Maven suite on JDK 25 | Full test suite | **FAILED** | Historical result; Mockito/Byte Buddy Java 25 compatibility and database configuration errors. |
| Live backend health | `GET /actuator/health` | **PASSED** | Returned `{"status":"UP"}`. |
| System information | `GET /api/system/info` | **PASSED** | Project and pilot-area information returned. |
| Places API | `GET /api/places` | **PASSED** | Returned 62 places. |
| Facilities API | `GET /api/places/87/facilities` | **PASSED** | Returned HTTP 200 with an empty collection. |
| Barriers API | `GET /api/barriers` | **PASSED** | Returned an empty collection. |
| Guest authentication endpoint | `GET /api/auth/me` | **PASSED** | Returned HTTP 204 for an anonymous user. |
| Guest preferences security | `GET /api/preferences` | **PASSED** | Returned HTTP 401 for an anonymous user, as expected. |

---

## 2. Latest Maven Test Results — December 28

**Environment:** JDK 21
**Java home:** `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`

Latest selected test run:

- Tests run: **22**
- Failures: **0**
- Errors: **0**
- Skipped: **0**
- Build result: **BUILD SUCCESS**

The anonymous authentication test was updated to expect HTTP 204 when no authenticated principal exists.

The earlier December 26 selected test run reported 28/28 passing. These are separate runs with different test selections; the latest verified result is 22/22.

### Historical full-suite result

The earlier full Maven test run using the system JDK 25 encountered:

- Mockito/Byte Buddy compatibility errors because the installed Byte Buddy version did not officially support Java 25.
- Database integration errors because the MySQL connection and database environment were unavailable at that time.

A complete JDK 21 full-suite rerun has not yet been verified.

---

## 3. Live Browser QA — December 28

| Browser test | Result | Evidence / Notes |
|---|---|---|
| Map loads | **PASS** | Map displayed successfully. |
| Place markers | **PASS** | Place markers displayed. |
| OpenStreetMap attribution | **PASS** | Attribution visible. |
| Place search | **PASS** | Search results updated. |
| Category filtering | **PASS** | Results updated after filtering. |
| Place details panel | **PASS** | Selected place details displayed. |
| Facility empty state | **PASS** | Displayed "No facility observations recorded for this place." |
| Large Text ON/OFF | **PASS** | Both states visibly changed the interface. |
| High Contrast ON/OFF | **PASS** | Both states visibly changed the interface. |
| Keyboard-only navigation | **PASS** | Tab and Shift+Tab navigation worked. |
| Visible keyboard focus | **PASS** | Focus outline was visible on interactive controls. |
| Enter/Space activation | **PASS** | Tested keyboard activation worked. |
| Mobile viewport | **PASS — user tested** | User reported successful mobile viewport testing. |
| Browser zoom at 200% | **PASS — user tested** | User reported successful 200% zoom testing. |
| Registration/login/logout | **PASS — user reported** | User reported successful sign-up, sign-in and sign-out testing. |
| Empty routing graph message | **PASS** | Correctly displayed that no accessible route was available because the routing graph was empty. |
| Actual route calculation | **NOT TESTED** | No route nodes or edges are currently loaded. |

### Routing limitation

The database currently has no route nodes or route edges.

The frontend correctly reports that no accessible route is available. This is the expected empty-graph state, not proof that actual pedestrian route calculation works.

---

## 4. Facilities Integration

The frontend now calls:

`GET /api/places/{id}/facilities`

Implemented behavior:

- Displays a loading message while observations are fetched.
- Displays facility observations when records exist.
- Displays status, category, description, measurements and observation date when available.
- Displays an explicit empty state when the API returns an empty collection.
- Displays an error message if the request fails.
- Uses text-based DOM rendering for API-provided content.

**Verified:** API response and browser empty state.

**Not yet verified:** Rendering a real facility observation record.

An empty facility response does not mean the place has no facilities. It means no facility observations have been recorded for that place.

---

## 5. Authentication and Security Checks

| Check | Result |
|---|---|
| Anonymous `/api/auth/me` request | **PASS — HTTP 204** |
| Anonymous `/api/preferences` request | **PASS — HTTP 401** |
| Updated anonymous authentication controller test | **PASS** |
| Browser console after favicon and authentication fixes | **PASS — user reported no console errors** |
| Full registration workflow | **PASS — user reported** |
| Full login/logout workflow | **PASS — user reported** |
| Authenticated preferences workflow | **NOT TESTED** |
| Admin review authorization workflow | **NOT TESTED** |

The favicon is linked from `/assets/favicon.svg`. The accessibility stylesheet is linked from `/css/day3-accessibility.css`.

---

## 6. Remaining QA Work

The following checks have not yet been completed and must not be treated as passing:

1. Screen-reader testing and live announcement verification.
4. Actual facility record rendering.
6. Preferences workflow for an authenticated user.
7. Barrier submission workflow.
8. Volunteer survey submission workflow.
9. Admin review workflow using an authorized ADMIN account.
10. Actual pedestrian route calculation with a populated routing graph.
11. Empty-database behavior.
12. Full JDK 21 Maven test suite and database-backed integration tests.

---

## 7. Data Integrity and Project Constraints

- All 62 imported pilot places currently have `UNKNOWN` accessibility status.
- No accessibility observations or route data have been fabricated.
- An empty facilities response is not interpreted as proof that facilities are absent.
- No accessible route is claimed while the routing graph is empty.
- OpenStreetMap data establishes geographic information, not verified accessibility.
- Accessibility claims must remain appropriately unverified until supported by observations and the required review process.

---

## 8. Conclusion

The main Member 3 frontend implementation and several important integration fixes have been completed and verified.

The map, place search, category filtering, place details, facility empty state, accessibility controls and keyboard navigation have passed the browser checks performed on December 28.

The latest selected JDK 21 Maven tests passed 22/22, and the latest Maven packaging build succeeded.

However, the complete end-to-end QA process is not finished. Mobile, screen-reader, authenticated workflows, admin review, actual facility records, populated route calculation and full database-backed integration testing remain outstanding.

Only checks explicitly marked **PASS** above have been verified. Remaining work is explicitly marked **NOT TESTED**.

**Member 3 status:** Core frontend implementation substantially complete; final integration and comprehensive QA still in progress.
