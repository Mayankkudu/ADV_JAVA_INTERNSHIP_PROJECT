# AccessAble Mumbai — Data Quality, Local Sync & MySQL 8.0 GA Plan

- **Date:** 2027-01-02 (updated from 2026-12-31)
- **Branch:** `feature/backend-foundation`
- **Target Engine:** MySQL 8.0 GA only (verified `8.0.46`; never MySQL 8.4)

---

## 1. Category Normalization (`healthcare=clinic` / `amenity=clinic` → `CLINIC`) — COMPLETED

### Finding
In the initial staging mapping, both clinic entries were left as raw OSM `key=value` strings rather than uppercase category tokens:
- `"amenity=clinic": "amenity=clinic"`
- `"healthcare=clinic": "healthcare=clinic"`

In the 62-place pilot dataset ([osm_pilot_places_import.sql](../data/osm/staging/osm_pilot_places_import.sql)), **1 record** used `healthcare=clinic`:
- `place_id = 41`, `osm_id = 8959220642` (`NODE`), *Sanjeevani Endoscopy Centre*.

### Applied Resolution (2027-01-01)
1. Updated [osm_category_mapping.json](../data/osm/staging/osm_category_mapping.json), [osm_pilot_places_import.json](../data/osm/staging/osm_pilot_places_import.json), [osm_pilot_places_import.sql](../data/osm/staging/osm_pilot_places_import.sql), and MySQL `places` so `amenity=clinic` and `healthcare=clinic` map to **`CLINIC`** (aligned with `PlaceRepository.search` and frontend `COMMON_CATEGORIES`).
2. Preserved original OSM tags (`"amenity=clinic"`, `"healthcare=clinic"`) inside `original_categories` and `osm_tags` in the staging and import JSON files.
3. Verified `GET /api/places?category=CLINIC` returns `place_id = 41` (*Sanjeevani Endoscopy Centre*, `CLINIC`, `UNKNOWN`).

---

## 2. Near-Duplicate Places Audit (`osm_type` + `osm_id` + OSM Geometry) — CLOSED

All 62 records in `osm_pilot_places_import.json` were audited pairwise by Haversine distance (`<= 60 m`), normalized name similarity, and raw polygon/node geometry in [osm_pilot_raw.json](../data/osm/raw/osm_pilot_raw.json).

### A. Four Candidate OSM Node/Way Pairs — Keep-Separate Release Rationale

| Pair | Record A (`place_id` / `osm_type` / `osm_id`) | Record B (`place_id` / `osm_type` / `osm_id`) | Geometry Finding | Stage 3–4 Release Decision & Rationale |
|---|---|---|---|---|
| 1 | `place_id = 36` — `NODE 7429146813` *Main Garden* (`PARK`) | `place_id = 54` — `WAY 786333343` *Oberoi Gardens Main Garden* (`PARK`) | `NODE 7429146813` (`19.2100321, 72.8696116`) lies inside the 24-node polygon of `WAY 786333343` (`2.7 m` centroid offset) | **Keep both rows for pilot release.** Preserves `62` places and `place_id` `1..62` stability for handover/QA; if merged post-pilot, retain `WAY 786333343` (richer name + polygon) after 3-member sign-off |
| 2 | `place_id = 46` — `WAY 277555167` *Jogging Park* (`PARK`) | `place_id = 53` — `WAY 786327606` *TBAF joggers park* (`PARK`) | `WAY 786327606` (`7`-node polygon bbox) lies inside `WAY 277555167` (`10`-node polygon bbox) with `0` shared OSM nodes (`3.3 m` centroid offset) | **Keep both rows for pilot release.** Different upstream OSM tags (`source=local_knowledge` vs `opening_hours`) and zero shared nodes; preserve `place_id` `46` and `53` until post-pilot OSM cleanup |
| 3 | `place_id = 45` — `NODE 14462701592` *TURF* (`PLAYGROUND`) | `place_id = 62` — `WAY 1590913795` *TURF* (`PLAYGROUND`) | `NODE 14462701592` (`19.2080544, 72.8710027`) lies inside the 13-node polygon of `WAY 1590913795` with identical tags (`5.5 m` centroid offset) | **Keep both rows for pilot release.** Preserves `62`-place parity across handover & release checks; if merged post-pilot, retain `WAY 1590913795` after 3-member sign-off |
| 4 | `place_id = 33` — `NODE 5609870267` *BMC Dadoji Kond Dev Maidaan* (`PLAYGROUND`) | `place_id = 52` — `WAY 786325963` *BMC Dadoji Kondev Playground* (`PARK`) | `NODE 5609870267` (`19.2123614, 72.8720998`) lies inside the 6-node polygon of `WAY 786325963` (`21.4 m` centroid offset) | **Keep both rows for pilot release.** Carries distinct categories (`PLAYGROUND` vs `PARK`) and distinct `opening_hours` tags; defer category/record merge to post-pilot cleanup |

**Release decision:** Retaining all `62` places (`45 NODE`, `17 WAY`) keeps every `place_id` referenced in [MEMBER_1_INTEGRATION_HANDOVER.md](MEMBER_1_INTEGRATION_HANDOVER.md) and release-readiness checklists intact, without mutating OSM provenance or breaking existing QA scripts.

### B. Distinct Nearby Entities (Keep Separate Permanently)

| Record A | Record B | Distance | Reason to Keep Separate |
|---|---|---|---|
| `NODE 2725113107` — *Kotak Mahindra Bank* (`ATM`) | `NODE 5609870264` — *Kotak Mahindra Bank* (`BANK`) | `360.9 m` | Different facility types (`ATM` vs `BANK`) at distinct coordinates |
| `NODE 4624928646` — *HDFC Bank* (`ATM`) | `NODE 5268302361` — *HDFC Bank* (`BANK`) | `625.3 m` | Different facility types (`ATM` vs `BANK`) at distinct coordinates |
| `WAY 810414417` — *BMC Garden* (`PARK`) | `WAY 810414418` — *BMC Garden* (`PARK`) | `135.1 m` | Two separate nearby park polygons (`19.2062641, 72.8790766` vs `19.2070844, 72.8800253`) |
| *McDonald's*, *Cafe Coffee Day*, *Pizza Hut*, *Thakur Miraj Cinemas* | Co-located businesses | `9.3–36.3 m` | Distinct venues in the same shopping complex |
| *ICICI*, *HDFC*, *Yes*, *Bank of Maharashtra*, *Canara Bank* | Adjacent bank branches | `3.2–28 m` | Distinct bank branches along the same block |

---

## 3. Deterministic, Idempotent Shared QA Sync Procedure

On a fresh local MySQL 8.0 install, execute the 4 SQL scripts in exact dependency order:
1. `database/schema.sql` *(fresh DB initialization only; requires admin DDL privileges and creates all 11 tables + 3 circular FKs)*
2. `data/osm/staging/osm_pilot_places_import.sql` *(idempotent via `ON DUPLICATE KEY UPDATE osm_id = VALUES(osm_id)`)*
3. `database/facilities_seed.sql` *(idempotent via `ON DUPLICATE KEY UPDATE facility_name = VALUES(facility_name)`)*
4. `data/osm/staging/osm_pilot_route_graph_import.sql` *(idempotent via `ON DUPLICATE KEY UPDATE` on `route_nodes` and `WHERE NOT EXISTS` on `route_edges`)*

On an already-initialized `accessable_mumbai` database (`MySQL 8.0.46`, `127.0.0.1:3306`):

1. **Confirm MySQL 8.0 version, port, and least-privilege grants (`accessable_app`, never `root` in `.env`):**
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p -e "SELECT VERSION(), @@port, CURRENT_USER(); SHOW GRANTS FOR CURRENT_USER();" accessable_mumbai
   ```
   Expected grants: `SELECT, INSERT, UPDATE, DELETE` on `accessable_mumbai.*` only.
2. **Create a pre-import / pre-QA backup outside Git (`backups/`):**
   ```powershell
   New-Item -ItemType Directory -Force -Path ".\backups" | Out-Null
   $ts = Get-Date -Format "yyyyMMdd_HHmmss"
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --single-transaction --no-tablespaces --databases accessable_mumbai --result-file=".\backups\accessable_mumbai_pre_qa_$ts.sql"
   ```
3. **Synchronize data idempotently (`places` → `facilities` → `route_graph`):**
   ```powershell
   Get-Content -Raw "data\osm\staging\osm_pilot_places_import.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
   Get-Content -Raw "database\facilities_seed.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
   Get-Content -Raw "data\osm\staging\osm_pilot_route_graph_import.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
   ```
4. **Post-sync verification (`62 / 20 / 0 / 637 / 1,420`):**
   ```sql
   USE accessable_mumbai;
   SELECT (SELECT COUNT(*) FROM places) AS places_cnt,
          (SELECT SUM(overall_accessibility_status = 'UNKNOWN') FROM places) AS unknown_places,
          (SELECT COUNT(*) FROM facilities) AS facilities_cnt,
          (SELECT COUNT(*) FROM place_facilities) AS place_facilities_cnt,
          (SELECT COUNT(*) FROM route_nodes) AS nodes_cnt,
          (SELECT COUNT(*) FROM route_edges) AS edges_cnt,
          (SELECT SUM(accessibility_status = 'UNKNOWN') FROM route_edges) AS unknown_edges,
          (SELECT SUM(from_node = to_node) FROM route_edges) AS self_loops,
          (SELECT SUM(distance_m <= 0) FROM route_edges) AS non_pos_dist;
   ```
   Verified result (`2027-01-02`): `62` places (`62` `UNKNOWN`), `20` facilities, `0` `place_facilities`, `637` `route_nodes`, `1,420` `route_edges` (`1,420` `UNKNOWN`, `0` self-loops, `0` non-positive distances).

---

## 4. MySQL 8.0 GA Verification Status

- **Target confirmed:** Running **MySQL `8.0.46`** (`MySQL Community Server - GPL`) on `127.0.0.1:3306` (never MySQL 8.4).
- **Native `CHECK` constraint enforcement:** Verified `ENFORCED = YES` on all `14` `CHECK` constraints in `information_schema.TABLE_CONSTRAINTS`.
- **Runtime security & validation:** Runtime `.env` uses least-privilege `accessable_app@localhost` (`SELECT, INSERT, UPDATE, DELETE` on `accessable_mumbai.*` only; never `root`), and `application.properties` keeps `spring.jpa.hibernate.ddl-auto=validate`.
- **Service safety rule:** Do not stop, uninstall, replace, or migrate an existing MySQL service without explicit team approval.
