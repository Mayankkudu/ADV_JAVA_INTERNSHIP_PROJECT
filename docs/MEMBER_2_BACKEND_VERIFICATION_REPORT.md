# AccessAble Mumbai — Member 2 Backend & Routing Verification Report

**Date:** 2027-01-02  
**Branch:** `feature/backend-foundation` (built on `25cb096` plus Member 2 verification tests & report)  
**Scope:** Member 2 Work Packages A, B, and C + Section 3.3 Test Reconciliation from the *Project Review & Major Work Plan*

---

## 1. Environment & Database Baseline (Local Machine vs. Handover Reference)

| Check | Local Execution Environment (Verified) | Member 1 Import Environment (Reference from `25cb096`) |
|---|---|---|
| **Java / JDK** | Oracle JDK `21.0.10` LTS (`build 21.0.10+8-LTS-217`) | JDK 21 |
| **Build Tool** | Apache Maven `3.9.16` | Maven (`mvn -B -o test`) |
| **OS** | Windows 11 (`amd64`) | Windows (Member 1 workstation) |
| **MySQL Version** | `8.0.4-rc-log` (`localhost:3306`, schema `accessable_mumbai`) | `8.0.46` (Community Server GPL) |
| **Hibernate DDL Mode** | `spring.jpa.hibernate.ddl-auto=validate`, `open-in-view=false` | `validate` |
| **Committed Schema / DB State** | 11 InnoDB tables valid; all 11 tables currently contain **`0` rows** locally | 62 `places`, 20 `facilities`, 0 `place_facilities`, 637 `route_nodes`, 1,420 `route_edges` |

> **Honest environment note:** Because Member 1's pilot SQL imports (`62` places, `20` facilities, `637` route nodes, `1,420` directed edges) ran on Member 1's MySQL `8.0.46` workstation, the local `accessable_mumbai` schema on this machine (`MySQL 8.0.4-rc-log`) has `0` persistent rows across all 11 tables. To test the real Thakur Village pilot graph deterministically against MySQL `8.0.4-rc-log` without polluting or requiring pre-imported rows, `PilotGraphContractIntegrationTest` loads `data/osm/staging/osm_pilot_route_graph_staging.json` inside a rolled-back `@Transactional` Spring Boot test (reusing existing rows by `osm_node_id` if already imported).

---

## 2. Work Package A — Graph & Route Correctness

### Contract & Entity Alignment (`ROUTE_GRAPH_IMPORT_CONTRACT.md` vs. Java/SQL)
- **`RouteNodeEntity` -> `route_nodes`**: Maps `nodeId` (`node_id`), `osmNodeId` (`osm_node_id`, unique nullable `BIGINT`), `latitude`/`longitude` (`DECIMAL(10,7)`), `nodeType`, `hasAudibleSignal`, `hasTrafficSignal`, `hasTactileWarning`, and `landmarkDescription`.
- **`RouteEdgeEntity` -> `route_edges`**: Maps `edgeId` (`edge_id`), directed `fromNode` (`from_node`) and `toNode` (`to_node`), `distanceM` (`distance_m`, `DECIMAL(10,2)`), `widthCm`, `slopePercent`, `hasStairs`, `hasTactilePaving`, `hasOverheadObstacle`, `hasOpenDrain`, `hasOpenManhole`, `surfaceCondition`, `blocked` (`is_blocked`), `accessibilityStatus` (`ENUM('ACCESSIBLE','PARTIAL','INACCESSIBLE','UNKNOWN','UNAVAILABLE')`, defaulting to `UNKNOWN`), `sourceSurveyId`, and `observedAt`.
- **Directed-Edge Enforcement (`RouteCalculationService.toCoreEdge`)**: Passes `bidirectional = false` for every row from `route_edges` so reverse edges are never synthesized in Java; two-way streets require explicit forward and reverse rows in SQL (`1,420` directed rows in `osm_pilot_route_graph_import.sql`).
- **Staged Topology Confirmed**: `data/osm/staging/osm_pilot_route_graph_staging.json` verified with `637` nodes, `1,420` directed edges, and `5` connected components (`620` nodes in `comp_1`, plus `4` boundary fragments of `5`, `5`, `4`, and `3` nodes).

### Route Verification Cases Executed Against MySQL `8.0.4-rc-log`
| Scenario | Expected Outcome | Verified By |
|---|---|---|
| Staged 637-node / 1,420-edge Thakur Village graph load under `ddl-auto=validate` | Persists cleanly with `UNKNOWN` status & `NULL` measurements | `PilotGraphContractIntegrationTest` |
| Main-component route (`osmNodeId` `245680404` -> `8571448810`) with `avoidUnknown=false` | `routeFound=true`, `verificationStatus="UNVERIFIED"`, explicit `UNKNOWN` warnings, `coordinates.size() == nodeIds.size()`, `directions.size() == edgeIds.size() + 1` | `PilotGraphContractIntegrationTest` |
| Main-component route (`osmNodeId` `245680404` -> `8571448810`) with `avoidUnknown=true` | `routeFound=false`, `verificationStatus="NO_ROUTE"`, empty `coordinates`, exclusion warning | `PilotGraphContractIntegrationTest` |
| Boundary fragment disconnected pairs (`245680404` -> `349131639` and `2249268465`) with `avoidUnknown=false` | `routeFound=false`, `verificationStatus="NO_ROUTE"` | `PilotGraphContractIntegrationTest` |
| Directed one-way edge (`A -> B` only) | `A -> B` returns route; `B -> A` returns `NO_ROUTE` | `RouteControllerIntegrationTest`, `DijkstraRouterTest` |
| `stepFree`, `minWidthCm`, `maxSlopePercent`, stairs, blocked edges, `NULL` attributes | Excludes stairs/narrow/steep/blocked/unavailable/inaccessible; `NULL` attributes trigger `NO_ROUTE` when `avoidUnknown=true` and warning when `avoidUnknown=false` | `RouteControllerIntegrationTest`, `DijkstraRouterTest` |
| `APPROVED` vs. `PENDING` barriers on nodes/edges | `PENDING` barrier does not block route; `APPROVED` edge or node barrier blocks route (`NO_ROUTE`) | `RouteControllerIntegrationTest` |
| `UNVERIFIED` -> `PARTIALLY_VERIFIED` -> `VERIFIED` progression after `EDGE` survey approvals | Updates `source_survey_id`, status, and `avoidUnknown=true` passability | `PilotGraphContractIntegrationTest` |
| Empty routing graph (`0` nodes in DB) | Honest `200 OK` with `routeFound=false`, `verificationStatus="NO_ROUTE"` (validated live & integration) | `RouteControllerIntegrationTest`, live smoke test |

---

## 3. Work Package B — Facility & Data API Behavior

- **Unrecorded Place Facilities (`GET /api/places/{id}/facilities`)**: Returns `200 []` when a valid place has zero rows in `place_facilities`, and `404` for non-existent place IDs (`<= 0` or missing). Catalogue rows in `facilities` without a matching `place_facilities` row are never returned or inferred as `NO`. (`PlaceFacilityIntegrationTest`, `PlaceFacilityServiceTest`)
- **All 5 Facility Statuses Preserved Distinctly**: `YES`, `NO`, `UNKNOWN`, `PARTIAL`, and `UNAVAILABLE` serialize verbatim in `PlaceFacilityResponse` (`measuredValue`, `unit`, `observedAt`, `sourceSurveyId`), ordered by `category ASC, facilityName ASC`. (`PlaceFacilityIntegrationTest`)
- **Normalized `CLINIC` Category & Frozen Search Contract**: `GET /api/places?category=CLINIC` and `GET /api/places?query=...&category=CLINIC` return matching `CLINIC` records while preserving `UNKNOWN` accessibility status; obsolete `GET /api/places/search` returns `4xx` and is not exposed. (`PilotGraphContractIntegrationTest`, `PlaceControllerTest`, `FrontendContractAndSessionTest`)

---

## 4. Work Package C — Security, Auth & Workflow Verification

| Area | Verified Behavior | Tests Proving It |
|---|---|---|
| **Self-Registration & BCrypt** | `POST /api/auth/register` always assigns `USER` regardless of client payload `role`, stores BCrypt hash via `PasswordEncoder`, never returns `passwordHash`/`password_hash`, rejects weak/invalid fields (`400`) and duplicate case-insensitive email (`409`). | `AuthControllerTest`, `AuthAndPreferencesIntegrationTest`, live smoke test |
| **Session Lifecycle & Guest Contract** | `GET /api/auth/me` returns `204 No Content` for unauthenticated guests and `200` for signed-in sessions; `POST /api/auth/logout` invalidates session so subsequent `/api/auth/me` returns `204`. | `AuthControllerTest`, `FrontendContractAndSessionTest`, live smoke test |
| **Role & Ownership Boundaries** | Anonymous cannot access `/api/preferences`, `POST /api/barriers`, `/api/surveys`, or `/api/admin/**` (`401`). `USER` is forbidden from `POST /api/surveys` (`403`). `USER` and `VOLUNTEER` are forbidden from `/api/admin/**` (`403`). Preferences endpoints scope strictly to authenticated session principal. | `PreferencesControllerTest`, `AuthAndPreferencesIntegrationTest`, `SurveyAndBarrierSecurityControllerTest` |
| **Survey Staging & Own-List Scoping** | `POST /api/surveys` enforces exact-one target (`placeId`, `edgeId`, or `nodeId`), ignores spoofed client `userId`/`status`, stays `PENDING`, and leaves live place/edge/node untouched until approved. `GET /api/surveys` returns only the logged-in volunteer's own submissions, while `GET /api/admin/surveys?status=PENDING` exposes all pending submissions to `ADMIN`. | `SurveyAndBarrierWorkflowIntegrationTest` |
| **Transactional Admin Review & Rollback** | `ADMIN` `APPROVED` or `REJECTED` review runs in a single `@Transactional` boundary: updates survey/barrier status, creates `verifications` record (barriers), updates target place/edge/node provenance (`source_survey_id`, `observed_at`) on approval, writes `audit_logs` (`SURVEY_APPROVED`/`REJECTED`, `BARRIER_APPROVED`/`REJECTED`), and rolls back cleanly if any persistence step fails. | `SurveyAndBarrierWorkflowIntegrationTest`, `ReviewTransactionRollbackTest` |
| **Public Barrier Visibility** | `GET /api/barriers` exposes `APPROVED` barriers only; `PENDING` and `REJECTED` barriers stay hidden publicly. | `SurveyAndBarrierWorkflowIntegrationTest`, `SurveyAndBarrierSecurityControllerTest` |

---

## 5. Reconciled Full JDK 21 Maven Test Result (Single Clean Run)

- **Command:** `mvn clean verify` (from repository root, `2027-01-02T18:36+05:30`, duration `59.459 s`)
- **Database:** Local MySQL `8.0.4-rc-log` (`127.0.0.1:3306/accessable_mumbai`), Hibernate `ddl-auto=validate`

| Module | Test Class | Run | Failures | Errors | Skipped |
|---|---|---:|---:|---:|---:|
| `accessable-core` | `ProjectConstantsTest` | 1 | 0 | 0 | 0 |
| `accessable-core` | `DijkstraRouterTest` | 6 | 0 | 0 | 0 |
| **`accessable-core` Subtotal** | **2 classes** | **7** | **0** | **0** | **0** |
| `accessable-web` | `AccessableMumbaiApplicationTests` | 1 | 0 | 0 | 0 |
| `accessable-web` | `AuthAndPreferencesIntegrationTest` | 2 | 0 | 0 | 0 |
| `accessable-web` | `AuthControllerTest` | 5 | 0 | 0 | 0 |
| `accessable-web` | `FrontendContractAndSessionTest` | 4 | 0 | 0 | 0 |
| `accessable-web` | `PilotGraphContractIntegrationTest` | 3 | 0 | 0 | 0 |
| `accessable-web` | `PlaceControllerTest` | 4 | 0 | 0 | 0 |
| `accessable-web` | `PlaceFacilityIntegrationTest` | 1 | 0 | 0 | 0 |
| `accessable-web` | `PreferencesControllerTest` | 4 | 0 | 0 | 0 |
| `accessable-web` | `RouteControllerIntegrationTest` | 5 | 0 | 0 | 0 |
| `accessable-web` | `SurveyAndBarrierSecurityControllerTest` | 2 | 0 | 0 | 0 |
| `accessable-web` | `SurveyAndBarrierWorkflowIntegrationTest` | 4 | 0 | 0 | 0 |
| `accessable-web` | `PlaceRepositoryIntegrationTest` | 1 | 0 | 0 | 0 |
| `accessable-web` | `PlaceFacilityServiceTest` | 3 | 0 | 0 | 0 |
| `accessable-web` | `PlaceMapperTest` | 3 | 0 | 0 | 0 |
| `accessable-web` | `PlaceServiceTest` | 4 | 0 | 0 | 0 |
| `accessable-web` | `ReviewTransactionRollbackTest` | 2 | 0 | 0 | 0 |
| **`accessable-web` Subtotal** | **16 classes** | **48** | **0** | **0** | **0** |
| `survey-client` | *(placeholder module; no Java sources/tests)* | 0 | 0 | 0 | 0 |
| **Full Reactor Total** | **18 test classes** | **55** | **0** | **0** | **0** |

---

## 6. Live Packaged JAR HTTP Smoke Test (MySQL `8.0.4-rc-log`, port `18082`)

Executed against `accessable-web/target/accessable-web-0.1.0-SNAPSHOT.jar --server.port=18082`, followed by deleting the synthetic smoke user row (`smoke_m2@example.invalid`) so local DB remained unmodified:

- `GET /actuator/health` -> `{"status":"UP"}`
- `GET /api/system/info` -> `{"pilotArea":"Thakur Village, Kandivali East","project":"AccessAble Mumbai","status":"backend-foundation-ready"}`
- `GET /api/auth/me` (guest) -> `204`
- `GET /api/places?category=CLINIC` (local `0`-row DB) -> `200 []`
- `GET /api/barriers` -> `200 []`
- `POST /api/routes/calculate` -> `200` with `routeFound: false`, `verificationStatus: "NO_ROUTE"`, empty `coordinates`, explanatory message
- `POST /api/auth/register` -> `201`, role `USER`, no password hash
- `POST /api/auth/login` -> `200` + session cookie -> `GET /api/auth/me` -> `200` -> `PUT /api/preferences` -> `200`
- `POST /api/auth/logout` -> `204` -> subsequent `GET /api/auth/me` -> `204`

---

## 7. Known Gaps & Next Integration Notes

1. **Local DB Import Sync:** Local MySQL (`8.0.4-rc-log`) still holds `0` rows while Member 1's SQL artifacts (`data/osm/staging/osm_pilot_places_import.sql`, `database/facilities_seed.sql`, `data/osm/staging/osm_pilot_route_graph_import.sql`) are committed and ready to import if local live-UI/route browsing (Member 3 QA) will run against this machine.
2. **MySQL Minor Version Difference:** This workstation runs MySQL `8.0.4-rc-log` (development/test) where `CHECK` constraints are parsed but not enforced at runtime; application-level Bean Validation + service checks enforce all bounds/target invariants (`8.0.46` is the target GA version).
3. **`survey-client` Module:** Remains a placeholder POM with `0` Java sources and `0` tests.
4. **API Contract:** No changes were made to `docs/API.md`; all tested endpoints match the frozen contract.
