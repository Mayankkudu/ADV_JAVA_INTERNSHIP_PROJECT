# AccessAble Mumbai — Member 1 Integration Handover (Member 2 & Member 3)

- **Date:** 2027-01-01
- **Database:** `accessable_mumbai` (MySQL `8.0.46`, `127.0.0.1:3306`)
- **Import Report:** [PILOT_DATABASE_IMPORT_REPORT.md](PILOT_DATABASE_IMPORT_REPORT.md)

> **Important:** All **62 places** and all **1,420 route edges** remain **`UNKNOWN`**. `place_facilities` has **`0` rows** (a `200 []` response from `GET /api/places/{id}/facilities` means no observations have been recorded yet, **not** that the facility is absent).

---

## 1. Handover for Member 2 (Backend & Routing)

### 1.1 Live Surrogate ID Ranges & Safe Query Strategy
Do **not** assume `node_id` or `edge_id` start at `1`. Because earlier `@Transactional` test runs advanced InnoDB `AUTO_INCREMENT`, the live imported IDs are:
- **`route_nodes.node_id`:** `29` .. `665` (`637` rows)
- **`route_edges.edge_id`:** `25` .. `1444` (`1,420` rows)
- **`places.place_id`:** `1` .. `62` (`62` rows; `entrance_node_id` is `NULL` on all 62 so `RouteCalculationService` resolves nearest `route_nodes` via Haversine)

**Recommended safe query strategy for tests & scripts:**
Look up `node_id` dynamically by `osm_node_id` or landmark rather than hardcoding surrogate keys across fresh DBs:
```sql
SELECT node_id, osm_node_id, latitude, longitude, node_type, landmark_description
FROM route_nodes
WHERE osm_node_id IN (1177162897, 1180784779, 1180801993);
```

### 1.2 Verified Live Test Targets (Main Component — 620 / 637 Nodes)
Sample named intersections and connected edge IDs verified in `accessable_mumbai`:

| `node_id` | `osm_node_id` | Coordinates | Landmark | Sample Outgoing `(to_node, edge_id, distance_m)` |
|---:|---:|---|---|---|
| `37` | `1177162897` | `19.2000977, 72.8787386` | `Akurli Road / Thakur Village Road` | `(640, 39, 29.26)`, `(641, 61, 7.18)`, `(643, 227, 3.96)` |
| `40` | `1177221648` | `19.2019474, 72.8786461` | `Thakur Village Road` | `(38, 74, 17.77)`, `(39, 75, 28.78)`, `(99, 385, 89.68)` |
| `46` | `1180784727` | `19.2092212, 72.8728913` | `Thakur Road` | `(59, 111, 39.07)`, `(48, 900, 98.37)`, `(552, 901, 108.57)` |
| `48` | `1180784759` | `19.2083466, 72.8727501` | `Thakur Road` | `(62, 157, 46.12)`, `(334, 898, 81.71)`, `(46, 899, 98.37)`, `(385, 917, 13.76)` |
| `52` | `1180784779` | `19.2102770, 72.8729539` | `Evershine Road / Thakur Road` | `(44, 147, 36.94)`, `(283, 888, 16.49)`, `(552, 904, 9.01)`, `(384, 1187, 14.75)` |
| `53` | `1180784797` | `19.2103597, 72.8708731` | `Evershine Road` | `(551, 172, 6.74)`, `(68, 173, 56.79)`, `(524, 882, 50.31)`, `(277, 883, 91.08)` |
| `55` | `1180784803` | `19.2103879, 72.8691042` | `Dattani Park Road / Evershine Road` | `(536, 200, 6.28)`, `(60, 1169, 33.10)`, `(371, 1189, 10.43)` |
| `65` | `1180801982` | `19.2113182, 72.8729924` | `Thakur Road` | `(282, 146, 24.14)`, `(44, 150, 78.93)`, `(76, 151, 90.04)` |
| `66` | `1180801993` | `19.2118581, 72.8766048` | `Evershine Road` | `(72, 180, 212.86)`, `(287, 213, 7.28)`, `(562, 1330, 31.30)` |

### 1.3 Verified Disconnected Boundary Fragments (For `NO_ROUTE` Tests)
Routing between any main-component node (e.g., `37` or `52`) and any node in Fragments 2–5 below must return `routeFound = false`, `verificationStatus = "NO_ROUTE"`:

- **Fragment 2 (5 nodes):** `node_id` `[34, 192, 195, 197, 250]` (`osm_node_id`: `349131639`, `2249268473`, `2249268478`, `2249268481`, `3792771207`)
- **Fragment 3 (5 nodes):** `node_id` `[188, 190, 193, 196, 198]` (`osm_node_id`: `2249268465`, `2249268471`, `2249268476`, `2249268480`, `2249268483`)
- **Fragment 4 (4 nodes, Asha Nagar Road):** `node_id` `[33, 183, 184, 185]` (`osm_node_id`: `245680890`, `2249268447`, `2249268450`, `2249268453`) — also carries the 6 OSM `surface_condition = 'asphalt'` edges (`edge_id` `1073..1078`)
- **Fragment 5 (3 nodes):** `node_id` `[445, 486, 487]` (`osm_node_id`: `10945599988`, `11056658767`, `11056658768`)

### 1.4 Expected Behavior on Current Pilot Data
- **`avoidUnknown = false`:** Routes across the 620-node main component should succeed (`routeFound = true`) with `verificationStatus = "UNVERIFIED"` and explicit `UNKNOWN` warnings.
- **`avoidUnknown = true`:** All `1,420` edges are `UNKNOWN`, so every multi-node route request must return `routeFound = false` and `verificationStatus = "NO_ROUTE"` until verified observations are approved via `ADMIN` survey review.

---

## 2. Handover for Member 3 (Frontend & Accessibility QA)

### 2.1 Facilities Catalogue (`20` rows, `facility_id` `21..40`)
`place_facilities` has **0 rows** until volunteer surveys or verified admin observations are approved. When testing `GET /api/places/{id}/facilities`, every place currently returns `200 []` (meaning **no observations recorded**, not that facilities are absent).

| `facility_id` | Category | Facility Name |
|---:|---|---|
| `21` | `MOBILITY` | Step-Free Entrance |
| `22` | `MOBILITY` | Wheelchair Ramp |
| `23` | `MOBILITY` | Accessible Elevator / Lift |
| `24` | `MOBILITY` | Accessible Restroom |
| `25` | `MOBILITY` | Handrails |
| `26` | `MOBILITY` | Wide Doorway (>= 90 cm) |
| `27` | `MOBILITY` | Accessible Parking |
| `28` | `MOBILITY` | Seating / Rest Area |
| `29` | `VISION` | Tactile Paving |
| `30` | `VISION` | Audible Crossing Signal |
| `31` | `VISION` | Braille Signage |
| `32` | `VISION` | High-Contrast Markings |
| `33` | `VISION` | Audio Announcements |
| `34` | `VISION` | Adequate Lighting |
| `35` | `HEARING` | Visual Alert System |
| `36` | `HEARING` | Hearing Loop / Assistive Listening |
| `37` | `HEARING` | Captioned / Visual Display |
| `38` | `COGNITIVE` | Clear Wayfinding Signage |
| `39` | `COGNITIVE` | Quiet / Low-Sensory Space |
| `40` | `GENERAL` | Trained Staff Assistance |

### 2.2 Representative `places` IDs & Nearest Main-Component Nodes for UI Route QA
All `62` places (`place_id` `1..62`) are in `accessable_mumbai` with `overall_accessibility_status = 'UNKNOWN'`:

| `place_id` | Name | Category | Nearest `node_id` | Distance to Node |
|---:|---|---|---:|---:|
| `1` | Samata Nagar | `BUS_STATION` | `571` | `28.5 m` |
| `2` | DMart | `SUPERMARKET` | `565` | `21.5 m` |
| `5` | Police Station, Thakur Village | `POLICE` | `602` | `24.1 m` |
| `12` | Apollo | `PHARMACY` | `555` | `10.2 m` |
| `16` | Inox Movie | `CINEMA` | `249` | `20.3 m` |
| `35` | DNA Multispeciality Hospital - Mumbai | `HOSPITAL` | `623` | `21.7 m` |
| `39` | Akurli Maternity Home | `HOSPITAL` | `93` | `27.3 m` |
| `40` | ESIC Hospital | `HOSPITAL` | `93` | `40.1 m` |
| `41` | Sanjeevani Endoscopy Centre | `CLINIC` *(note 1)* | `499` | `34.4 m` |
| `50` | Thakur Stadium | `PARK` | `394` | `74.6 m` |

*(Note 1)* `place_id = 41` was normalized from `healthcare=clinic` to `CLINIC` across `osm_category_mapping.json`, `osm_pilot_places_import.json`, `osm_pilot_places_import.sql`, and MySQL `places`, and verified live via `GET /api/places?category=CLINIC`. Original OSM tags remain preserved in the JSON files.

---

## 3. Stage 3–4 Shared QA Sync, Least-Privilege Grants, QA Accounts & Rollback

### 3.1 Confirmed Target QA Database & Least-Privilege Grants (Verified `2027-01-02`)
- **MySQL version & port:** `8.0.46` on `127.0.0.1:3306` (`accessable_mumbai`; never MySQL `8.4`).
- **Runtime `.env` user:** `accessable_app` (`DB_URL=jdbc:mysql://localhost:3306/accessable_mumbai`; **no `root`** in `.env`).
- **Verified `SHOW GRANTS FOR CURRENT_USER()` output:**
  - `GRANT USAGE ON *.* TO 'accessable_app'@'localhost'`
  - `GRANT SELECT, INSERT, UPDATE, DELETE ON accessable_mumbai.* TO 'accessable_app'@'localhost'`
- **Pre-QA backup (outside Git):** `backups/accessable_mumbai_pre_qa_20270102_185738.sql` (`197,912` bytes, `mysqldump --single-transaction --no-tablespaces` exit `0`, ignored by `/backups/` in `.gitignore`).
- **Idempotent 3-script sync rerun check (`2027-01-02`):** Re-executed `osm_pilot_places_import.sql`, `facilities_seed.sql`, and `osm_pilot_route_graph_import.sql` (all exit `0`) and verified exact counts: **`62`** places (`62` `UNKNOWN`), **`20`** facilities, **`0`** `place_facilities`, **`637`** `route_nodes`, **`1,420`** `route_edges` (`1,420` `UNKNOWN`, `0` self-loops, `0` non-positive distances).
- *(Fresh empty machine note: run `database/schema.sql` first as a privileged MySQL 8.0 admin user, then run the 3 idempotent data SQL files above.)*

### 3.2 Controlled Local QA Account Provisioning (Zero Real Passwords in Git)
For Member 3 authenticated browser QA (`USER`, `VOLUNTEER`, `ADMIN`):

1. **Standard `USER` account (public self-registration):**
   Register via `POST /api/auth/register` (or the Account tab UI), which always assigns `role = 'USER'` and hashes the password with BCrypt server-side:
   ```json
   {
     "name": "QA Standard User",
     "email": "qa.user@local.test",
     "password": "<choose-local-qa-password-min-8-chars>"
   }
   ```
2. **Controlled local QA `VOLUNTEER` and `ADMIN` accounts:**
   Register both accounts via `POST /api/auth/register` using locally chosen passwords (never commit real passwords to Git, docs, or `.env`), then promote their roles locally in MySQL:
   ```sql
   USE accessable_mumbai;
   UPDATE users SET role = 'VOLUNTEER' WHERE email = 'qa.volunteer@local.test';
   UPDATE users SET role = 'ADMIN'     WHERE email = 'qa.admin@local.test';
   SELECT user_id, name, email, role FROM users ORDER BY user_id;
   ```
   Confirm `qa.user@local.test` remains `USER`, `qa.volunteer@local.test` is `VOLUNTEER`, and `qa.admin@local.test` is `ADMIN`.

### 3.3 Post-QA Rollback & Pre-Survey Clean Restore Procedure
If Member 3 approves test barriers or surveys during E2E QA and the team wants to restore the clean pre-survey state (`all UNKNOWN`, `0` `place_facilities`, `0` approved barriers):

1. **Obtain explicit team approval** before running any destructive SQL or dump restore.
2. **Verify backup file:** Confirm `backups/accessable_mumbai_pre_qa_20270102_185738.sql` (or a newer pre-QA dump) exists and inspect current row counts first.
3. **Option A — Full pre-QA dump restore (team-approved, replaces all post-backup rows including QA users/preferences):**
   ```powershell
   Get-Content -Raw ".\backups\accessable_mumbai_pre_qa_20270102_185738.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4
   ```
   *(Note: if the dump contains `CREATE DATABASE` / `CREATE TABLE` DDL statements, execute the restore using an account with DDL privileges or run Option B.)*
4. **Option B — Targeted DML reset to pre-survey `UNKNOWN` state (preserves QA `users` if desired, requires team sign-off):**
   ```sql
   USE accessable_mumbai;
   START TRANSACTION;
   DELETE FROM audit_logs;
   DELETE FROM verifications;
   DELETE FROM barriers;
   DELETE FROM place_facilities;
   UPDATE route_edges
      SET accessibility_status = 'UNKNOWN',
          width_cm = NULL,
          slope_percent = NULL,
          has_stairs = NULL,
          has_tactile_paving = NULL,
          has_overhead_obstacle = NULL,
          has_open_drain = NULL,
          has_open_manhole = NULL,
          is_blocked = NULL,
          source_survey_id = NULL,
          observed_at = NULL;
   UPDATE places SET overall_accessibility_status = 'UNKNOWN', entrance_node_id = NULL;
   DELETE FROM survey_submissions;
   COMMIT;
   ```
5. **Post-restore verification:** Re-run the Section 6 checks in [OSM_IMPORT_RUNBOOK.md](OSM_IMPORT_RUNBOOK.md) and confirm `62` places (`62` `UNKNOWN`), `20` facilities, `0` `place_facilities`, `637` nodes, and `1,420` edges (`1,420` `UNKNOWN`).
