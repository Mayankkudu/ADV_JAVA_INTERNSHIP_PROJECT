# AccessAble Mumbai — Pilot Database & OSM Import Runbook

## 1. Purpose
This runbook defines the deterministic, idempotent procedure to initialize, back up, synchronize, verify, and safely recover the pilot-area database (`accessable_mumbai`) from OpenStreetMap (OSM) staging assets and the facilities catalogue seed.

## 2. Environment
- **Database:** `accessable_mumbai`
- **Engine:** MySQL `8.0` GA (verified `8.0.46`; **never** MySQL `8.4`)
- **Runtime DB user:** `accessable_app@localhost` (`SELECT, INSERT, UPDATE, DELETE` on `accessable_mumbai.*` only; **never** configure `root` in `.env`)
- **Hibernate setting:** `spring.jpa.hibernate.ddl-auto=validate` (keep unchanged)

## 3. Input Files (Deterministic Order)
1. [database/schema.sql](../database/schema.sql) — Creates all 11 InnoDB tables and 3 circular foreign keys on a **fresh/empty** database (requires admin DDL privileges; do not re-run over existing tables).
2. [data/osm/staging/osm_pilot_places_import.sql](../data/osm/staging/osm_pilot_places_import.sql) — Imports 62 OSM pilot places (`CLINIC` normalized; all `UNKNOWN`).
3. [database/facilities_seed.sql](../database/facilities_seed.sql) — Imports 20 standardized facility definitions (`0` `place_facilities` rows).
4. [data/osm/staging/osm_pilot_route_graph_import.sql](../data/osm/staging/osm_pilot_route_graph_import.sql) — Imports 637 `route_nodes` and 1,420 directed `route_edges` (all `UNKNOWN`).

Provenance & mapping files:
- [data/osm/raw/osm_pilot_raw.json](../data/osm/raw/osm_pilot_raw.json)
- [data/osm/staging/osm_pilot_places_staging.json](../data/osm/staging/osm_pilot_places_staging.json)
- [data/osm/staging/osm_category_mapping.json](../data/osm/staging/osm_category_mapping.json)
- [data/osm/staging/osm_pilot_places_import.json](../data/osm/staging/osm_pilot_places_import.json)
- [data/osm/staging/osm_pilot_route_graph_staging.json](../data/osm/staging/osm_pilot_route_graph_staging.json)

## 4. Pre-Import / Pre-QA Backup (Outside Git)
Create and verify a database backup inside `/backups/` (ignored by `.gitignore`) before any import or E2E QA run:

```powershell
New-Item -ItemType Directory -Force -Path ".\backups" | Out-Null
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$backupPath = ".\backups\accessable_mumbai_pre_qa_$timestamp.sql"

& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" `
    -h 127.0.0.1 -P 3306 -u accessable_app -p `
    --single-transaction `
    --no-tablespaces `
    --databases accessable_mumbai `
    --result-file="$backupPath"

if ($LASTEXITCODE -ne 0) {
    throw "Database backup failed."
}

Write-Host "Backup created:" $backupPath
```

*(Note: `--no-tablespaces` and omitting `--events`/`--routines` allows least-privilege `accessable_app` to produce a clean exit-`0` logical backup without `SUPER` or `EVENT` privileges.)*

## 5. Idempotent Data Import Procedure
Run from the repository root after creating and verifying the backup:

```powershell
Get-Content -Raw "data\osm\staging\osm_pilot_places_import.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
Get-Content -Raw "database\facilities_seed.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
Get-Content -Raw "data\osm\staging\osm_pilot_route_graph_import.sql" | & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u accessable_app -p --default-character-set=utf8mb4 accessable_mumbai
```

Inspect any MySQL errors and verify counts before proceeding.

## 6. Post-Import Verification Queries
```sql
USE accessable_mumbai;

-- 1. Places summary (62 total, 45 NODE, 17 WAY, 62 UNKNOWN, 1 CLINIC)
SELECT COUNT(*) AS total_places,
       COUNT(DISTINCT osm_id) AS distinct_osm_ids,
       SUM(osm_type = 'NODE') AS node_places,
       SUM(osm_type = 'WAY') AS way_places,
       SUM(overall_accessibility_status = 'UNKNOWN') AS unknown_places,
       SUM(category = 'CLINIC') AS clinic_places
FROM places;

-- 2. Facilities & zero pre-seeded observations (20 facilities, 0 place_facilities)
SELECT category, COUNT(*) AS cnt FROM facilities GROUP BY category ORDER BY category;
SELECT COUNT(*) AS place_facilities_count FROM place_facilities;

-- 3. Route graph & integrity checks (637 nodes, 1,420 edges, 0 self-loops, positive distances, all UNKNOWN)
SELECT COUNT(*) AS total_nodes, COUNT(DISTINCT osm_node_id) AS distinct_osm_nodes FROM route_nodes;
SELECT COUNT(*) AS total_edges,
       SUM(from_node = to_node) AS self_loops,
       SUM(distance_m <= 0) AS non_positive_distance,
       SUM(accessibility_status = 'UNKNOWN') AS unknown_edges
FROM route_edges;
```

## 7. Expected Pilot Results (`62 / 20 / 0 / 637 / 1,420`)
- `places`: **62** total (`45` `NODE`, `17` `WAY`, `62` unique `osm_id`, `62` `UNKNOWN`, `1` `CLINIC`)
- `facilities`: **20** catalogue rows (`MOBILITY=8`, `VISION=6`, `HEARING=3`, `COGNITIVE=2`, `GENERAL=1`)
- `place_facilities`: **0** observations
- `route_nodes`: **637** (`167` `INTERSECTION`, `470` `WAYPOINT`, all signal/warning flags `NULL`)
- `route_edges`: **1,420** directed rows (`710` bidirectional pairs, `0` self-loops, `distance_m > 0`, `1,420` `UNKNOWN`)

## 8. Controlled Rollback & Post-QA Recovery
If an import fails or if Member 3 needs to restore the clean pre-survey (`all UNKNOWN`) state after E2E QA of barrier/survey approvals:
1. Stop further writes and inspect current row counts (`places`, `route_edges`, `barriers`, `survey_submissions`, `verifications`, `audit_logs`).
2. Confirm the exact pre-QA backup file in `backups/` and the target database (`accessable_mumbai` on MySQL `8.0.46`).
3. **Obtain explicit team approval before executing any destructive restore or cleanup SQL.** Never restore a backup blindly because a full restore overwrites newer users, preferences, or approved records.
4. For restoring from an approved pre-QA logical dump (`backups/accessable_mumbai_pre_qa_<timestamp>.sql`), run under team sign-off and re-verify the `62 / 20 / 0 / 637 / 1,420` counts and `UNKNOWN` statuses immediately afterward.

## 9. Project Rules
- Keep `UNKNOWN` and `NULL` distinct from `UNAVAILABLE` / `INACCESSIBLE` until verified via an approved survey.
- Preserve original OSM tags and IDs in JSON source/staging files.
- Keep `.env`, credentials, database backups, and `target/` outside Git.
- Keep `spring.jpa.hibernate.ddl-auto=validate` enabled.

## 10. Related Documentation
- [DATA_PROVENANCE.md](DATA_PROVENANCE.md)
- [DATA_QUALITY_AND_SYNC_PLAN.md](DATA_QUALITY_AND_SYNC_PLAN.md)
- [PILOT_DATABASE_IMPORT_REPORT.md](PILOT_DATABASE_IMPORT_REPORT.md)
- [MEMBER_1_INTEGRATION_HANDOVER.md](MEMBER_1_INTEGRATION_HANDOVER.md)
- [ROUTE_GRAPH_IMPORT_CONTRACT.md](ROUTE_GRAPH_IMPORT_CONTRACT.md)
- [ROUTE_GRAPH_VALIDATION_REPORT.md](ROUTE_GRAPH_VALIDATION_REPORT.md)
