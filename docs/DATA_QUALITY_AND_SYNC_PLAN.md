# AccessAble Mumbai — Data Quality, Local Sync & MySQL 8.0 GA Migration Plan

- **Date:** 2026-12-31
- **Branch:** `feature/backend-foundation`
- **Target Engine:** MySQL 8.0 only (never MySQL 8.4)

---

## 1. Category Normalization Proposal (`healthcare=clinic`)

### Finding
In [osm_category_mapping.json](file:///c:/Users/Mayank/OneDrive/Desktop/Internship%20Project/data/osm/staging/osm_category_mapping.json), both clinic entries were left as raw OSM `key=value` strings rather than uppercase category tokens:
- `"amenity=clinic": "amenity=clinic"`
- `"healthcare=clinic": "healthcare=clinic"`

In the 62-place pilot dataset ([osm_pilot_places_import.sql](file:///c:/Users/Mayank/OneDrive/Desktop/Internship%20Project/data/osm/staging/osm_pilot_places_import.sql)), **1 record** uses `healthcare=clinic`:
- `osm_id = 8959220642` (`NODE`), *Sanjeevani Endoscopy Centre*, category `healthcare=clinic`.

### Recommended Mapping
1. Update `osm_category_mapping.json` and future import mappings so both `"amenity=clinic"` and `"healthcare=clinic"` map to **`CLINIC`** (consistent with `HOSPITAL`, `PHARMACY`, `LABORATORY`, `HEALTHCARE`, `SUPERMARKET`).
2. Keep the original OSM tags preserved in `data/osm/staging/osm_pilot_places_staging.json` and `osm_pilot_places_import.json`.
3. **Team sign-off before mutating existing rows:** Coordinate with Member 3 (`COMMON_CATEGORIES` in `js/config.js` already lists `'clinic'`) and Member 1 before running any SQL `UPDATE places SET category = 'CLINIC' WHERE category IN ('healthcare=clinic', 'amenity=clinic');`.

---

## 2. Near-Duplicate Places Audit (`osm_type` + `osm_id` + Distance)

All 62 records in `osm_pilot_places_import.json` were checked pairwise by Haversine distance (`<= 60 m`) and normalized name similarity.

### A. Likely OSM Node/Way Duplicate Pairs (Review Recommended)

| Pair | Record A (`osm_type` / `osm_id`) | Record B (`osm_type` / `osm_id`) | Distance | Recommendation |
|---|---|---|---|---|
| 1 | `NODE 7429146813` — *Main Garden* (`PARK`) | `WAY 786333343` — *Oberoi Gardens Main Garden* (`PARK`) | `2.7 m` | Keep `WAY 786333343` (richer name + polygon centroid); mark `NODE 7429146813` for review/removal only after team sign-off |
| 2 | `WAY 277555167` — *Jogging Park* (`PARK`) | `WAY 786327606` — *TBAF joggers park* (`PARK`) | `3.3 m` | Overlapping OSM ways for the same park; verify in Overpass/JOSM and keep canonical `WAY` |
| 3 | `NODE 14462701592` — *TURF* (`PLAYGROUND`) | `WAY 1590913795` — *TURF* (`PLAYGROUND`) | `5.5 m` | Duplicate node inside turf polygon; prefer `WAY 1590913795` after review |
| 4 | `NODE 5609870267` — *BMC Dadoji Kond Dev Maidaan* (`PLAYGROUND`) | `WAY 786325963` — *BMC Dadoji Kondev Playground* (`PARK`) | `21.4 m` | Duplicate node + polygon for the same ground; review preferred `category` (`PLAYGROUND` vs `PARK`) before merging |

### B. Distinct Nearby Entities (Keep Separate)

| Record A | Record B | Distance | Reason to Keep Separate |
|---|---|---|---|
| `NODE 2725113107` — *Kotak Mahindra Bank* (`ATM`) | `NODE 5609870264` — *Kotak Mahindra Bank* (`BANK`) | `360.9 m` | Different facility types (`ATM` vs `BANK`) at distinct coordinates |
| `NODE 4624928646` — *HDFC Bank* (`ATM`) | `NODE 5268302361` — *HDFC Bank* (`BANK`) | `625.3 m` | Different facility types (`ATM` vs `BANK`) at distinct coordinates |
| `WAY 810414417` — *BMC Garden* (`PARK`) | `WAY 810414418` — *BMC Garden* (`PARK`) | `135.1 m` | Two separate nearby park polygons (`19.2062641, 72.8790766` vs `19.2070844, 72.8800253`) |
| *McDonald's*, *Cafe Coffee Day*, *Pizza Hut*, *Thakur Miraj Cinemas* | Co-located businesses | `9.3–36.3 m` | Distinct venues in the same shopping complex |
| *ICICI*, *HDFC*, *Yes*, *Bank of Maharashtra*, *Canara Bank* | Adjacent bank branches | `3.2–28 m` | Distinct bank branches along the same block |

---

## 3. Safe Local Sync Checklist (62-Place & Facilities Catalogue Import)

Run on the local `MySQL 8.0` instance (`localhost:3306`) **only** after verifying the target database and creating a backup:

1. **Confirm MySQL version and database:**
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p -e "SELECT VERSION(), @@port; USE accessable_mumbai; SHOW TABLES;"
   ```
2. **Create a pre-import backup outside Git (e.g., `backups/`):**
   ```powershell
   New-Item -ItemType Directory -Force -Path ".\backups" | Out-Null
   $ts = Get-Date -Format "yyyyMMdd_HHmmss"
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -h 127.0.0.1 -P 3306 -u root -p --single-transaction --databases accessable_mumbai --result-file=".\backups\accessable_mumbai_pre_sync_$ts.sql"
   ```
3. **Import the 62-place OSM dataset (`data/osm/staging/osm_pilot_places_import.sql`):**
   ```powershell
   Get-Content -Raw "data\osm\staging\osm_pilot_places_import.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4
   ```
4. **Import the facilities catalogue (`database/facilities_seed.sql`):**
   ```powershell
   Get-Content -Raw "database\facilities_seed.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4
   ```
5. **Post-import verification:**
   ```sql
   USE accessable_mumbai;
   SELECT COUNT(*) AS places_count, SUM(overall_accessibility_status = 'UNKNOWN') AS unknown_places FROM places;
   SELECT category, COUNT(*) AS cnt FROM facilities GROUP BY category ORDER BY category;
   SELECT COUNT(*) AS place_facility_observations FROM place_facilities;
   ```
   Expected: `places_count = 62`, `unknown_places = 62`, `facilities = 20` (`MOBILITY=8`, `VISION=6`, `HEARING=3`, `COGNITIVE=2`, `GENERAL=1`), `place_facility_observations = 0`.
6. **Routing graph (`data/osm/staging/osm_pilot_route_graph_import.sql`):** Import **only** after team review of [ROUTE_GRAPH_VALIDATION_REPORT.md](ROUTE_GRAPH_VALIDATION_REPORT.md).

---

## 4. MySQL `8.0.4-rc-log` → GA `MySQL 8.0 >= 8.0.16` Migration Plan (Approval Required)

> **Do not stop, uninstall, replace, or migrate the running `MySQL80` (`8.0.4-rc-log`) service without explicit team approval.**

1. **Why migrate:** `MySQL 8.0.4-rc-log` parses `CHECK` constraints in `database/schema.sql` without enforcing them at runtime. Upgrading to a stable **MySQL 8.0.x GA release (`>= 8.0.16`, e.g., `8.0.40+` or `8.0.46`)** enables native `CHECK` enforcement (`ERROR 3819`) alongside existing Java Bean Validation. (Never use MySQL 8.4.)
2. **Pre-migration backup:** Take a full logical dump (`mysqldump --single-transaction --routines --triggers --events --databases accessable_mumbai`) and verify the dump file is non-empty and restorable.
3. **Clean target provisioning:** Install/initialize a GA `MySQL 8.0.x (>= 8.0.16)` instance, apply `database/schema.sql`, create least-privilege `'accessable_app'@'localhost'` (`GRANT SELECT, INSERT, UPDATE, DELETE ON accessable_mumbai.*`), and restore/import approved data (`places`, `facilities`, and any approved records).
4. **Verification gates:**
   - Verify `SELECT VERSION()` reports `8.0.16+` and `information_schema.TABLE_CONSTRAINTS` shows `CHECK` constraints `ENFORCED = YES`.
   - Test `mvn clean verify` on JDK 21 with `spring.jpa.hibernate.ddl-auto=validate` and verify `AccessableMumbaiApplicationTests` + `RouteControllerIntegrationTest` pass with `0` skipped tests.
   - Update local `.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) without committing `.env`.
