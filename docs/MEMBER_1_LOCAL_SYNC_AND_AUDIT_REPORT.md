# AccessAble Mumbai — Member 1 Local Database Sync, Security & Audit Report

**Date:** 2027-01-02  
**Branch:** `feature/backend-foundation`  
**Target Database:** Local MySQL `8.0.4-rc-log` (`127.0.0.1:3306`, schema `accessable_mumbai`)

---

## 1. Pre-Sync Backup (Outside Git)

Before importing any SQL into the local database, a full backup was created inside the gitignored `.\backups\` directory:
- **Backup file:** `.\backups\accessable_mumbai_pre_sync_20270102_190427.sql` (`15,874` bytes)
- **Pre-import state:** All 11 schema tables existed (`0` rows across all tables)

---

## 2. Synchronized Pilot Datasets & Integrity Verification

Imported sequentially in deterministic order:
1. `data/osm/staging/osm_pilot_places_import.sql`
2. `database/facilities_seed.sql`
3. `data/osm/staging/osm_pilot_route_graph_import.sql`

### Post-Import SQL Verification Results (`accessable_app@localhost`)

| Check | Result |
|---|---|
| **`places` total / types / status** | `62` total (`45` `NODE`, `17` `WAY`), `62` distinct `osm_id`, **`62` `UNKNOWN`** |
| **Normalized `CLINIC` category** | `1` (`place_id=117`, *Sanjeevani Endoscopy Centre*, `osm_id=8959220642`) |
| **`facilities` catalogue** | `20` total (`MOBILITY=8`, `VISION=6`, `HEARING=3`, `COGNITIVE=2`, `GENERAL=1`) |
| **`place_facilities` observations** | **`0` rows** (unrecorded; no fabricated accessibility observations) |
| **`route_nodes` total / types / bounds** | `637` total (`167` `INTERSECTION`, `470` `WAYPOINT`, `637` distinct `osm_node_id`), lat `[19.2000294, 19.2129880]`, lon `[72.8680005, 72.8806325]` |
| **`route_edges` total / status / checks** | `1,420` directed rows (`710` bidirectional pairs), **`1,420` `UNKNOWN`**, `0` self-loops (`from_node = to_node`), `0` non-positive distances, `0` orphan FK edges, `6` edges with OSM `surface_condition = 'asphalt'` |

> **Local QA surrogate IDs for Member 3 / live smoke verification:**  
> On this local MySQL instance (`AUTO_INCREMENT` after integration test rollbacks):
> - `places`: `place_id` range shifted dynamically (`CLINIC` *Sanjeevani Endoscopy Centre* is `place_id=117`; query by `/api/places?category=CLINIC` rather than hardcoding IDs).  
> - `route_nodes`: main component `osm_node_id=245680404` -> `node_id=696`, `osm_node_id=8571448810` -> `node_id=1026`; boundary fragment `osm_node_id=349131639` -> `node_id=701`.

---

## 3. Least-Privilege Runtime User (`accessable_app@localhost`)

- **Template script added:** [database/grants_least_privilege.sql](file:///c:/Users/Mayank/OneDrive/Desktop/Internship%20Project/database/grants_least_privilege.sql) (placeholder password only; zero real credentials committed).
- **Applied grants verified (`SHOW GRANTS FOR CURRENT_USER()`):**
  - `GRANT USAGE ON *.* TO 'accessable_app'@'localhost'`
  - `GRANT SELECT, INSERT, UPDATE, DELETE ON accessable_mumbai.* TO 'accessable_app'@'localhost'`
- **Runtime `.env`:** Switched locally from `root` to `accessable_app@localhost` (kept outside Git).
- **Negative DDL check:** Running `CREATE TABLE accessable_mumbai.ddl_test_forbidden (id INT);` as `accessable_app@localhost` exited with `1`: `ERROR 1142 (42000): CREATE command denied to user 'accessable_app'@'localhost' for table 'ddl_test_forbidden'`.

---

## 4. Geometric Audit of 4 Near-Duplicate OSM Places (`osm_pilot_raw.json`)

Checked raw OSM node coordinates and polygon vertex rings in `data/osm/raw/osm_pilot_raw.json` (and recorded in [docs/DATA_QUALITY_AND_SYNC_PLAN.md](file:///c:/Users/Mayank/OneDrive/Desktop/Internship%20Project/docs/DATA_QUALITY_AND_SYNC_PLAN.md)):

| Pair | Element A | Element B | Geometric Proof | Action Taken |
|---|---|---|---|---|
| 1 | `NODE 7429146813` (*Main Garden*, `PARK`) | `WAY 786333343` (*Oberoi Gardens Main Garden*, `PARK`, 24 vertices) | Node is **inside** `WAY 786333343` (`12.73 m` to vertex mean) | Kept both during pilot to preserve stable `62`-place import; dedup candidate for future PR (`WAY` preferred) |
| 2 | `WAY 277555167` (*Jogging Park*, `PARK`, 10 vertices) | `WAY 786327606` (*TBAF joggers park*, `PARK`, 7 vertices) | **7 / 7 vertices** of `WAY 786327606` lie **inside** `WAY 277555167` (`16.01 m` vertex mean) | Kept both during pilot; `WAY 786327606` carries richer `name` and `opening_hours` (`06:00-11:00,17:00-21:00`) |
| 3 | `NODE 14462701592` (*TURF*, `PLAYGROUND`) | `WAY 1590913795` (*TURF*, `PLAYGROUND`, 13 vertices) | Node is **inside** `WAY 1590913795` (`2.57 m` to vertex mean; identical `description` tag) | Clear node+way duplicate; kept both during pilot, prefer `WAY 1590913795` on future dedup PR |
| 4 | `NODE 5609870267` (*BMC Dadoji Kond Dev Maidaan*, `PLAYGROUND`) | `WAY 786325963` (*BMC Dadoji Kondev Playground*, `PARK`, 6 vertices) | Node is **inside** `WAY 786325963` (`16.80 m` to vertex mean) | Duplicate node+polygon with differing `opening_hours` & category (`PLAYGROUND` vs `PARK`); kept both pending team category choice |

---

## 5. QA Test Accounts & Rollback Procedure (Zero Committed Secrets)

For Member 3 browser E2E testing:
1. **Standard `USER`:** Register via `POST /api/auth/register` or the Account tab UI (role `USER` is enforced server-side).
2. **`VOLUNTEER` / `ADMIN` accounts:** First register a regular user locally via `/api/auth/register`, then promote the synthetic QA test account locally as DB `root` (never commit passwords or real user PII):
   ```sql
   USE accessable_mumbai;
   UPDATE users SET role = 'VOLUNTEER' WHERE email = '<local-qa-volunteer-email>';
   UPDATE users SET role = 'ADMIN' WHERE email = '<local-qa-admin-email>';
   ```
3. **Post-QA Rollback (Team Approval Required):** Do **not** restore the backup blindly if real user submissions should be kept. To reset strictly back to the clean `62 / 20 / 0 / 637 / 1,420` pilot baseline (`0` users/barriers/surveys) on local QA after approval, restore `database/schema.sql` and re-run the 3 pilot SQL scripts (or restore from the verified pre-QA dump in `.\backups\`).

---

## 6. Verification Against Populated DB as `accessable_app@localhost`

- **`mvn clean verify`** (Oracle JDK `21.0.10`, Apache Maven `3.9.16`, `59.710 s`, runtime DB user `accessable_app@localhost` on MySQL `8.0.4-rc-log`):
  - `accessable-core`: **7 passed, 0 failed, 0 errors, 0 skipped**
  - `accessable-web`: **48 passed, 0 failed, 0 errors, 0 skipped**
  - `survey-client`: **0 tests** (placeholder module)
  - **Total:** **55/55 passed, 0 failures, 0 errors, 0 skipped**
- **Live HTTP verification (`accessable-web-0.1.0-SNAPSHOT.jar --server.port=18083`)**:
  - `GET /api/places` -> `62` places; `GET /api/places?category=CLINIC` -> `1` (*Sanjeevani Endoscopy Centre*)
  - `GET /api/places/117/facilities` -> `200 []`
  - `POST /api/routes/calculate` (`node_id=696 -> 1026`, `avoidUnknown=false`) -> `routeFound=true`, `totalDistanceMeters=70.16`, `verificationStatus=UNVERIFIED`, `warnings` count `2`
  - `POST /api/routes/calculate` (`node_id=696 -> 1026`, `avoidUnknown=true`) -> `routeFound=false`, `verificationStatus=NO_ROUTE`
  - `POST /api/routes/calculate` (`node_id=696 -> 701`, boundary fragment, `avoidUnknown=false`) -> `routeFound=false`, `verificationStatus=NO_ROUTE`
