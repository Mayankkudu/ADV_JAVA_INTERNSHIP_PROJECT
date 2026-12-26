# AccessAble Mumbai — Frontend & Integration Test Report (Member 3)

**Date:** 2026-12-26  
**Branch:** `feature/frontend-map`  
**Repository:** `ACCESSABLE-MUMBAI-TEAM`

---

## 1. Summary of Executed Checks

| Category | Scope | Result | Notes |
|---|---|---|---|
| JavaScript syntax | `node --check` on `config.js`, `api.js`, `map.js`, `app.js` | **PASSED** (4/4) | Zero syntax errors |
| Static frontend verification | Custom Node script checking asset paths, Leaflet 1.9.4 CDN links, 128 `byId()` DOM bindings, pilot center & bounding box, 5 status states, canonical `start*`/`end*` route fields, no `localStorage`, responsive/theme CSS rules | **PASSED** (13/13 checks) | Executed after final frontend edits |
| Maven compile & resource packaging | `mvn test-compile` on JDK 21 (`accessable-core`, `accessable-web`, `survey-client`) | **PASSED** | All 6 static files packaged into `accessable-web/target/classes/static/` |
| Maven unit & WebMVC tests (JDK 21) | `ProjectConstantsTest`, `DijkstraRouterTest`, `AuthControllerTest`, `PlaceControllerTest`, `PreferencesControllerTest`, `SurveyAndBarrierSecurityControllerTest`, `PlaceMapperTest`, `PlaceServiceTest` | **PASSED** (28/28 tests) | 7 in `accessable-core` + 21 in `accessable-web` |
| Maven full suite (default system JDK 25) | `mvn test` with system default JDK 25.0.4.1 | **FAILED** (7 core passed; 7 web passed; 25 web errored) | 14 Mockito `@WebMvcTest` failed due to Byte Buddy lacking Java 25 support; 11 DB tests failed due to missing MySQL/DB env |
| DB-backed Spring Boot integration tests | `AccessableMumbaiApplicationTests`, `AuthAndPreferencesIntegrationTest`, `RouteControllerIntegrationTest`, `SurveyAndBarrierWorkflowIntegrationTest`, `PlaceRepositoryIntegrationTest`, `ReviewTransactionRollbackTest` | **BLOCKED** (11 errors) | MySQL port `127.0.0.1:3306` unreachable and `.env` / `DB_USERNAME` / `DB_PASSWORD` not configured |
| Live server + interactive browser E2E test | Booting Spring Boot and testing UI flows in a browser | **NOT PERFORMED (BLOCKED)** | Requires MySQL 8 running with `database/schema.sql` and `.env` credentials |

---

## 2. Detailed Maven Test Results

### A. Executed on JDK 21 (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`)
Command:
```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn -pl accessable-core,accessable-web test "-Dtest=ProjectConstantsTest,DijkstraRouterTest,PlaceMapperTest,PlaceServiceTest,AuthControllerTest,PlaceControllerTest,PreferencesControllerTest,SurveyAndBarrierSecurityControllerTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

- `accessable-core`:
  - `ProjectConstantsTest`: **1/1 passed**
  - `DijkstraRouterTest`: **6/6 passed**
- `accessable-web` (non-DB unit & MockMvc controller tests):
  - `AuthControllerTest`: **5/5 passed**
  - `PlaceControllerTest`: **3/3 passed**
  - `PreferencesControllerTest`: **4/4 passed**
  - `SurveyAndBarrierSecurityControllerTest`: **2/2 passed**
  - `PlaceMapperTest`: **3/3 passed**
  - `PlaceServiceTest`: **4/4 passed**
- Total on this run: **28 tests run, 0 failures, 0 errors, 0 skipped**.
- Spring Boot logs during `AuthControllerTest` confirmed:
  `WelcomePageHandlerMapping : Adding welcome page: class path resource [static/index.html]`

### B. Executed on Default System JDK 25 (`mvn test`)
- `accessable-core`: **7/7 passed**.
- `accessable-web`: **32 tests run, 0 failures, 25 errors, 0 skipped**:
  - **14 Mockito `@WebMvcTest` errors:** `Java 25 (69) is not supported by the current version of Byte Buddy which officially supports Java 24 (68)`. Resolved by running with the installed JDK 21 (`pom.xml` targets Java 21).
  - **11 JPA/MySQL integration test errors:** `Unable to determine Dialect without JDBC metadata` because `.env` is absent and MySQL on `127.0.0.1:3306` is unreachable.

---

## 3. Frontend Verification Details

Executed via `node --check` and verification script after final edits to `accessable-web/src/main/resources/static/`:
- Verified syntax of `js/config.js`, `js/api.js`, `js/map.js`, `js/app.js` (exit code 0).
- Verified `index.html` links `/css/styles.css`, `/js/config.js`, `/js/api.js`, `/js/map.js`, `/js/app.js`, and Leaflet `1.9.4` CSS/JS.
- Verified all 128 `byId(...)` element IDs referenced in `app.js` exist in `index.html`.
- Verified pilot center (`19.2059442, 72.8745916`) and pilot bounds (`S=19.2, W=72.868, N=19.213, E=72.881`).
- Verified all 5 `AccessibilityStatus` values (`ACCESSIBLE`, `PARTIAL`, `INACCESSIBLE`, `UNKNOWN`, `UNAVAILABLE`) are defined and `UNKNOWN` is kept separate from `UNAVAILABLE`.
- Verified zero `localStorage` usage and zero outdated `destination*` route field names.
- Verified responsive breakpoints (`@media (max-width: 960px)`, `@media (max-width: 560px)`) and `body.high-contrast` / `body.large-text` rules in `css/styles.css`.

---

## 4. Known Blockers & Remaining Work

1. **MySQL 8 Setup Needed for Integration & Browser Testing:**
   - MySQL is not currently reachable on `localhost:3306` and `.env` is not present.
   - **Remaining work:** Start MySQL 8, run `database/schema.sql`, create `.env` from `.env.example`, run `mvn test` on JDK 21, launch `mvn -pl accessable-web spring-boot:run`, and perform manual browser verification across desktop and mobile viewports (map tiles, place markers, route polyline, login/register, preferences, barriers, volunteer survey, admin review).
2. **External Old Workspace Access:**
   - Reading from `C:\Users\kumkum mali\Desktop\ACCESSABLE-MUMBAI` was blocked by permission denial, so the frontend was authored directly in `ACCESSABLE-MUMBAI-TEAM` merged with the existing placeholder `index.html`. If any custom styling or copy from that older folder is desired later, the owner can compare manually.
3. **Default Java Version on Machine:**
   - System `PATH` currently defaults to JDK 25 while `pom.xml` targets Java 21. Developers should set `JAVA_HOME` to JDK 21 when running Maven tests locally.


# Frontend Test Report — Member 3

## Automated tests

| Test | Result |
|---|---|
| JavaScript syntax checks | [PASS/FAIL] |
| Maven tests | [PASS/FAIL] |
| Git diff check | [PASS/FAIL] |
| Backend health endpoint | [PASS/FAIL] |
| System info endpoint | [PASS/FAIL] |
| Places endpoint | [PASS/FAIL] |
| Barriers endpoint | [PASS/FAIL] |

## Browser QA

| Test | Result |
|---|---|
| Page loads | [PASS/FAIL] |
| Large Text ON/OFF | [PASS/FAIL] |
| High Contrast ON/OFF | [PASS/FAIL] |
| Search and category filter | [PASS/FAIL/BLOCKED] |
| Empty places state | [PASS/FAIL] |
| Map and attribution | [PASS/FAIL] |
| Route validation | [PASS/FAIL] |
| Authentication | [PASS/FAIL/BLOCKED] |
| Barrier form | [PASS/FAIL] |
| Volunteer survey | [PASS/FAIL/BLOCKED] |
| Keyboard navigation | [PASS/FAIL] |
| Mobile layout | [PASS/FAIL] |
| 200% zoom | [PASS/FAIL] |

## Limitations

- Places and barriers endpoints may return empty arrays.
- Tests requiring actual place records or specific user roles are marked BLOCKED when those are unavailable.
- No fabricated accessibility observations or routes were used.

## Conclusion

Member 3 frontend work has been reviewed against the Day 1 and Day 2 requirements. Only the tests explicitly marked PASS have been verified.