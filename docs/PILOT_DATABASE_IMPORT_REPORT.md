# AccessAble Mumbai — Member 1 Pilot Database Import, Audit & Integrity Report

- **Date:** 2027-01-01
- **Role:** Member 1 — Database, OSM Data & Integration
- **Branch:** `feature/backend-foundation` (`HEAD: 36db824`)
- **Target Database:** `accessable_mumbai` on `127.0.0.1:3306`
- **Target Engine:** MySQL `8.0.46` (`MySQL Community Server - GPL`)

> **Accessibility Honesty Statement:** OpenStreetMap geographic data does **not** prove physical accessibility. All **62 places** (`overall_accessibility_status = 'UNKNOWN'`) and all **1,420 directed route edges** (`accessibility_status = 'UNKNOWN'`) remain `UNKNOWN`. All unmeasured edge attributes (`width_cm`, `slope_percent`, `has_stairs`, `has_tactile_paving`, `has_overhead_obstacle`, `has_open_drain`, `has_open_manhole`, `is_blocked`, `source_survey_id`, `observed_at`) and node signal/warning flags remain `NULL`. The `place_facilities` table contains **0 observations**; no sample or fabricated accessibility data was inserted.

---

## 1. Work Package A — Pre-Import Audit

### 1.1 Git & Workspace Hygiene Audit
- Checked local repository state on `feature/backend-foundation`: local working tree was clean at `3083269` (`test: align guest session contract`).
- Fetched `origin` and fast-forwarded `feature/backend-foundation` to `origin/feature/backend-foundation` at `36db824` (`feat(data,backend): add facilities seed, staged pilot route graph, quality plan, and Post-Day-3 tests`).
- Confirmed `database/jdbc-test/` is not present in this repository and `.gitignore` excludes `/backups/` and `.env`.
- Credentials in `.env` were never copied into any report, SQL log, or tracked file.

### 1.2 Import Contract & Staged SQL Audit
Reviewed [ROUTE_GRAPH_IMPORT_CONTRACT.md](ROUTE_GRAPH_IMPORT_CONTRACT.md), [database/schema.sql](../database/schema.sql), `RouteNodeEntity`, `RouteEdgeEntity`, `PlaceEntity`, `RouteCalculationService`, [database/facilities_seed.sql](../database/facilities_seed.sql), and [osm_pilot_route_graph_import.sql](../data/osm/staging/osm_pilot_route_graph_import.sql):

| Audit Area | Finding | Status |
|---|---|---|
| Schema vs JPA entity alignment | `route_nodes`, `route_edges`, `places`, `facilities`, `place_facilities` columns, types, precision (`DECIMAL(10,7)` / `DECIMAL(10,2)`), and ENUMs match `RouteNodeEntity`, `RouteEdgeEntity`, `PlaceEntity`, and `RouteCalculationService` | **PASS** |
| Native `CHECK` enforcement | Contract notes historical `8.0.4-rc-log`; live `MySQL 8.0.46` enforces all 14 `CHECK` constraints (`ENFORCED = YES` in `information_schema.TABLE_CONSTRAINTS`) | **PASS** |
| Table ordering & FK integrity | `osm_pilot_route_graph_import.sql` inserts all `637` `route_nodes` before inserting `1,420` `route_edges` via `JOIN` on `route_nodes.osm_node_id`; `0` missing FK references | **PASS** |
| Directed-edge rule | `1,420` directed edges represent `710` bidirectional two-way path pairs (`0` asymmetric one-way edges, `0` self-loops, all `distance_m > 0`) | **PASS** |
| Transaction & rerun safety | Single `START TRANSACTION; ... COMMIT;` per SQL script; `facilities_seed.sql` uses `ON DUPLICATE KEY UPDATE`; `route_nodes` uses `ON DUPLICATE KEY UPDATE`; `route_edges` uses `WHERE NOT EXISTS (from_node, to_node)` | **PASS** |
| Staging JSON parity & bounds | `osm_pilot_route_graph_staging.json` and `.sql` both hold `637` nodes and `1,420` edges; all coordinates lie within `19.200000..19.213000`, `72.868000..72.881000` (`0` out-of-bounds) | **PASS** |
| Accessibility honesty | `637` nodes have `NULL` signal/tactile flags; `1,420` edges have `accessibility_status = 'UNKNOWN'`; `6` edges carry `surface_condition = 'asphalt'` from OSM `way 1204814511` (`1,414` `NULL`) | **PASS** |

*Note on surrogate IDs:* Because earlier `@Transactional` integration tests ran against `accessable_mumbai` and rolled back, InnoDB `AUTO_INCREMENT` started at `facility_id = 21`, `node_id = 29`, and `edge_id = 25` rather than `1`. All joins in `osm_pilot_route_graph_import.sql` resolve `node_id` dynamically via `osm_node_id`, so surrogate ID offsets did not cause any FK mismatch.

### 1.3 Near-Duplicate Places Audit (OSM Geometry Verification)
Verified the 4 candidate pairs listed in [DATA_QUALITY_AND_SYNC_PLAN.md](DATA_QUALITY_AND_SYNC_PLAN.md) directly against raw OSM geometry in [osm_pilot_raw.json](../data/osm/raw/osm_pilot_raw.json):

1. **Pair 1 (`NODE 7429146813` *Main Garden* vs `WAY 786333343` *Oberoi Gardens Main Garden*):** Confirmed `NODE 7429146813` (`19.2100321, 72.8696116`) lies **inside** the 24-node polygon of `WAY 786333343`. Recommended action: keep `WAY 786333343` when team approves deduplication.
2. **Pair 2 (`WAY 277555167` *Jogging Park* vs `WAY 786327606` *TBAF joggers park*):** Confirmed `WAY 786327606` (`7`-node polygon bbox `19.2094727..19.2100746, 72.8720063..72.8726742`) lies completely inside `WAY 277555167` (`10`-node polygon bbox `19.2093074..19.2102162, 72.8718335..72.8728547`) with `0` shared OSM nodes. Recommended action: confirm canonical `WAY` with team before retiring the duplicate.
3. **Pair 3 (`NODE 14462701592` *TURF* vs `WAY 1590913795` *TURF*):** Confirmed `NODE 14462701592` (`19.2080544, 72.8710027`) lies **inside** the 13-node polygon of `WAY 1590913795` and carries identical OSM tags (`leisure=playground`, `name=TURF`). Recommended action: keep `WAY 1590913795` when team approves deduplication.
4. **Pair 4 (`NODE 5609870267` *BMC Dadoji Kond Dev Maidaan* vs `WAY 786325963` *BMC Dadoji Kondev Playground*):** Confirmed `NODE 5609870267` (`19.2123614, 72.8720998`) lies **inside** the 6-node polygon of `WAY 786325963`. Recommended action: agree preferred category (`PLAYGROUND` vs `PARK`) and name before merging.

All **62 place records** and all distinct nearby businesses (e.g., separate `ATM`/`BANK` pairs, co-located mall venues, adjacent bank branches, and the two distinct `BMC Garden` ways `810414417` and `810414418`) were preserved untouched pending formal team merge sign-off.

### 1.4 Category Normalization (`healthcare=clinic` / `amenity=clinic` -> `CLINIC`)
- Confirmed `place_id = 41` (`osm_id = 8959220642`, *Sanjeevani Endoscopy Centre*) previously stored `category = 'healthcare=clinic'` while backend [DATA_QUALITY_AND_SYNC_PLAN.md](DATA_QUALITY_AND_SYNC_PLAN.md) recommended `'CLINIC'` and `origin/feature/frontend-map` (`28c0ba2`, `js/config.js`) already used `'CLINIC'` in `COMMON_CATEGORIES`.
- Applied the normalization across [osm_category_mapping.json](../data/osm/staging/osm_category_mapping.json), [osm_pilot_places_import.json](../data/osm/staging/osm_pilot_places_import.json), [osm_pilot_places_import.sql](../data/osm/staging/osm_pilot_places_import.sql), and MySQL `places` (`UPDATE places SET category = 'CLINIC' WHERE category IN ('healthcare=clinic', 'amenity=clinic');`).
- Original OSM tags (`"amenity=clinic"`, `"healthcare=clinic"`) remain preserved in `original_categories` and `osm_tags` inside the staging/import JSON files.
- Verified `place_id = 41` now returns `category = 'CLINIC'` and `overall_accessibility_status = 'UNKNOWN'`, and `GET /api/places?category=CLINIC` returns `1` matching record.

---

## 2. Work Package B — Safe Backup, Import & Verification

### 2.1 MySQL Version Proof
Executed against `127.0.0.1:3306` (`accessable_mumbai`):
- `VERSION()`: `8.0.46` (`MySQL Community Server - GPL`)
- `@@port`: `3306`
- `ENFORCED = YES` verified for all 14 `CHECK` constraints across `barriers`, `places`, `preferences`, `route_edges`, `route_nodes`, and `survey_submissions`.

### 2.2 Pre-Import Backup (Outside Git)
- **Backup file:** `backups/accessable_mumbai_pre_graph_import_20270101_204411.sql`
- **Timestamp:** `2027-01-01 20:44:11` (local)
- **Database:** `accessable_mumbai` (MySQL `8.0.46`)
- **Size:** `25,748` bytes
- **Verification:** `mysqldump --single-transaction --no-tablespaces --databases accessable_mumbai` exited with code `0`; verified `11` `CREATE TABLE` statements, `INSERT INTO places` present, `-- Dump completed on 2027-01-01 20:44:11`, and `git check-ignore -v` confirmed ignored by `.gitignore` (`/backups/`).

### 2.3 Before / After Table Counts & SQL Import Log

| Table | Before Import | After Import | Script Executed | Exit Code |
|---|---:|---:|---|---|
| `places` | `62` | `62` | Already synchronized (verified) | `—` |
| `facilities` | `0` | `20` | `database/facilities_seed.sql` | `0` |
| `place_facilities` | `0` | `0` | `—` (intentionally unpopulated) | `—` |
| `route_nodes` | `0` | `637` | `data/osm/staging/osm_pilot_route_graph_import.sql` | `0` |
| `route_edges` | `0` | `1,420` | `data/osm/staging/osm_pilot_route_graph_import.sql` | `0` |
| `users` / `preferences` / `barriers` / `survey_submissions` / `verifications` / `audit_logs` | `0` | `0` | `—` | `—` |

---

## 3. Post-Import Database Integrity Query Results

### 3.1 `places` Integrity (62 records)
- `total_places`: **62**
- `distinct_osm_ids`: **62**
- `node_places`: **45** | `way_places`: **17**
- `unknown_places` (`overall_accessibility_status = 'UNKNOWN'`): **62**
- `oob_places` (outside `19.200000..19.213000`, `72.868000..72.881000`): **0**
- `missing_names`: **0**

### 3.2 `facilities` & `place_facilities` Integrity (20 catalogue rows, 0 observations)
- `total_facilities`: **20** (`facility_id` `21..40`)
- Category distribution: `COGNITIVE = 2`, `GENERAL = 1`, `HEARING = 3`, `MOBILITY = 8`, `VISION = 6`
- `place_facilities_count`: **0**

### 3.3 `route_nodes` Integrity (637 nodes)
- `total_nodes`: **637** (`node_id` `29..665`)
- `distinct_osm_node_ids`: **637**
- Node types: `INTERSECTION = 167`, `WAYPOINT = 470`
- `oob_nodes`: **0**
- `non_null_node_flags` (`has_audible_signal`, `has_traffic_signal`, `has_tactile_warning`): **0**

### 3.4 `route_edges` Integrity (1,420 directed edges)
- `total_edges`: **1,420** (`edge_id` `25..1444`)
- `self_loops` (`from_node = to_node`): **0**
- `non_positive_distance` (`distance_m <= 0`): **0**
- `distance_m` range: `min = 0.97 m`, `max = 212.86 m`, `avg = 34.35 m`
- `missing_fk_edges` (invalid `from_node` or `to_node`): **0**
- `unknown_edges` (`accessibility_status = 'UNKNOWN'`): **1,420** | `non_unknown_edges`: **0**
- `non_null_unmeasured_attrs`: **0**
- `surface_populated_edges`: **6** (`edge_id` `1073..1078`, `surface_condition = 'asphalt'`)
- `directed_edges_with_reverse`: **1,420** (`710` bidirectional pairs)
- Connected components (verified on live DB): **5** (`620` main-component nodes = `97.3%`; `4` boundary fragments of `5, 5, 4, 3` nodes)

---

## 4. Current Test & Live Verification Summary (2027-01-01)

### 4.1 Full JDK 21 Maven Test Suite (Reconciled Current Run)
- **Date:** `2027-01-01`
- **Command:** `mvn -B -o test` (all modules; not a partial selection)
- **JDK:** `21.0.10` (`C:\Program Files\Java\jdk-21.0.10`)
- **Database:** `accessable_mumbai` on MySQL `8.0.46` (populated with `62` places, `20` facilities, `637` `route_nodes`, `1,420` `route_edges`)
- **Fix required for populated DB:** Updated [PlaceFacilityIntegrationTest.java](../accessable-web/src/test/java/com/accessablemumbai/web/controller/PlaceFacilityIntegrationTest.java) so `saveObservation()` reuses an existing `facilities` catalogue row by `facility_name` instead of failing with a duplicate-key error on `'Accessible Restroom'` once `facilities_seed.sql` is loaded.
- **Results (`BUILD SUCCESS`):**
  - `accessable-core`: `7` run, `0` failures, `0` errors, `0` skipped
  - `accessable-web`: `44` run, `0` failures, `0` errors, `0` skipped
  - `survey-client`: `0` tests (placeholder module)
  - **Total:** **`51` passed, `0` failures, `0` errors, `0` skipped**
- **Post-test DB count check:** Confirmed `@Transactional` tests rolled back cleanly (`places = 62`, `facilities = 20`, `place_facilities = 0`, `route_nodes = 637`, `route_edges = 1,420`, `users = 0`, `barriers = 0`, `survey_submissions = 0`).

### 4.2 Live Spring Boot API & Route Verification (Port `18080`, MySQL `8.0.46`)
- `GET /actuator/health` -> `200 {"status":"UP"}`
- `GET /api/places` -> `200`, `62` places, all `UNKNOWN`
- `GET /api/places?category=CLINIC` -> `200`, `1` record (`place_id = 41`, *Sanjeevani Endoscopy Centre*, `CLINIC`, `UNKNOWN`)
- `GET /api/places/2/facilities` -> `200 []` | `GET /api/places/999999/facilities` -> `404`
- `GET /api/barriers` -> `200 []` | `GET /api/auth/me` (guest) -> `204` | `GET /api/preferences` (guest) -> `401` | `GET /api/admin/surveys` (guest) -> `401`
- `POST /api/routes/calculate` (`startNodeId=37`, `endNodeId=52`, `avoidUnknown=false`) -> `200`, `routeFound=true`, `verificationStatus="UNVERIFIED"`, `totalDistanceMeters=1703.65`, `44` nodes, `43` edges, `44` coordinates, `44` directions, `86` warnings
- `POST /api/routes/calculate` (`startPlaceId=2` DMart, `endPlaceId=40` ESIC Hospital, `avoidUnknown=false`) -> `200`, `routeFound=true`, `verificationStatus="UNVERIFIED"`, `totalDistanceMeters=652.2`, `18` nodes, `17` edges
- `POST /api/routes/calculate` (`startPlaceId=2`, `endPlaceId=40`, `avoidUnknown=true`) -> `200`, `routeFound=false`, `verificationStatus="NO_ROUTE"`
- `POST /api/routes/calculate` (`startNodeId=37`, `endNodeId=34` Fragment 2, `avoidUnknown=false`) -> `200`, `routeFound=false`, `verificationStatus="NO_ROUTE"`
- `POST /api/routes/calculate` (coordinates `19.2059, 72.8745` -> `19.2102, 72.8729`, `avoidUnknown=false`) -> `200`, `routeFound=true`, `verificationStatus="UNVERIFIED"`, `totalDistanceMeters=685.57`
- Static UI assets (`/`, `/js/config.js`, `/js/api.js`, `/js/map.js`, `/js/app.js`, `/css/styles.css`, `/css/day3-accessibility.css`, `/assets/favicon.svg`) -> all `200 OK`

---

## 5. Rollback & Recovery Note

> **Never restore a backup blindly.** Obtain explicit team approval before executing any destructive recovery operation, as restoring overwrites any `users`, `preferences`, `barriers`, `survey_submissions`, or `audit_logs` created after the backup timestamp.

If an unrecoverable database defect is confirmed and team approval is granted:
1. Inspect the current DB error and row counts first without modifying existing services.
2. Verify the target backup file (`backups/accessable_mumbai_pre_graph_import_20270101_204411.sql`) and target database (`accessable_mumbai` on MySQL `8.0.46`).
3. Note that if only the imported route graph or facilities catalogue needs to be rolled back while preserving newer `places`, targeted deletion in FK order (`DELETE FROM route_edges WHERE source_survey_id IS NULL;` then `DELETE FROM route_nodes;` if no `places.entrance_node_id` / `barriers` / `survey_submissions` reference them) is safer than a full dump restore.
4. If full restoration is approved, verify row counts and run `mvn test` / Hibernate `ddl-auto=validate` immediately after restoring.
