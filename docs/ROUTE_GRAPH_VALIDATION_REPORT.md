# AccessAble Mumbai — Pedestrian Route Graph Staging & Validation Report

- **Date:** 2026-12-31
- **Source File:** `data/osm/raw/osm_pilot_raw.json` (Overpass API extract timestamp `2026-12-26T07:23:59Z`)
- **Attribution:** © OpenStreetMap contributors (ODbL 1.0)
- **Pilot Bounding Box:** South `19.200000`, West `72.868000`, North `19.213000`, East `72.881000` (Thakur Village, Kandivali East, Mumbai)
- **Staged Artifacts (NOT yet imported into production/local DB):**
  - `data/osm/staging/osm_pilot_route_graph_staging.json`
  - `data/osm/staging/osm_pilot_route_graph_import.sql`

---

## 1. Extraction & Filtering Rules Applied

Aligned with [ROUTE_GRAPH_IMPORT_CONTRACT.md](ROUTE_GRAPH_IMPORT_CONTRACT.md):

1. **Public pedestrian ways only:** Scanned `319` OSM `way` elements carrying a `highway` tag.
   - Excluded **`144` ways** tagged `access=private` (gated housing-society roads/alleys), plus `access=no` / `foot=no` / motorway/trunk ramps (`0` in this extract).
   - Excluded **`5` ways** whose segments fell completely outside the Thakur Village bounding box.
   - Included **`170` pedestrian-usable ways** (`residential`, `tertiary`, `footway`, `service`, `secondary`, `living_street`).
2. **Boundary clipping:** Included only consecutive node segments where **both** endpoints fall inside `19.200000..19.213000` latitude and `72.868000..72.881000` longitude.
3. **Directionality:** Because `route_edges` in `database/schema.sql` models directed edges (`from_node -> to_node`), two-way pedestrian paths emit **both** `(A -> B)` and `(B -> A)` directed rows; true pedestrian one-ways (`oneway:foot=yes` or `highway=footway` + `oneway=yes`, `0` in this extract) emit a single directed edge.
4. **Strict accessibility honesty:**
   - All `1,420` directed edges have **`accessibility_status = 'UNKNOWN'`**.
   - `width_cm`, `slope_percent`, `has_stairs`, `has_tactile_paving`, `has_overhead_obstacle`, `has_open_drain`, `has_open_manhole`, `is_blocked`, `source_survey_id`, and `observed_at` are **`NULL`**.
   - `surface_condition` is populated **only** where explicitly tagged on OSM (`6` directed edges from `way 1204814511`, `surface=asphalt`); all other `1,414` edges are `NULL`.
   - `has_traffic_signal` is `NULL` on all `637` staged nodes (the 2 OSM `traffic_signals` nodes in `osm_pilot_raw.json` fell outside the pilot bounding box).

---

## 2. Validation Results

| Check | Result |
|---|---|
| Raw `highway` ways scanned | `319` |
| Excluded (`access=private`) | `144` |
| Excluded (outside pilot bounding box) | `5` |
| Included OSM ways | `170` |
| Staged `route_nodes` | **`637`** (`167` `INTERSECTION`, `470` `WAYPOINT`) |
| Staged directed `route_edges` | **`1,420`** (`710` bidirectional pairs) |
| Duplicate edges skipped | `0` |
| Degenerate / self-loop segments skipped | `0` |
| Out-of-bounds nodes (`lat`/`lon` outside bbox) | **`0`** |
| Self-loop edges (`from_node == to_node`) | **`0`** |
| Non-positive `distance_m` (`<= 0`) | **`0`** |
| Edges with `accessibility_status <> 'UNKNOWN'` | **`0`** (`100%` `UNKNOWN`) |
| Edge `distance_m` range | Min `0.97 m`, Max `212.86 m`, Avg `34.35 m` |
| Connected components (undirected) | `5` (main network: **`620 / 637` nodes = `97.3%`**; 4 boundary fragments: `5, 5, 4, 3` nodes) |

### Edge Distribution by OSM `highway` Type

| OSM `highway` | Directed Edges |
|---|---|
| `residential` | `732` |
| `tertiary` | `534` |
| `footway` | `102` |
| `service` | `26` |
| `secondary` | `22` |
| `living_street` | `4` |
| **Total** | **`1,420`** |

---

## 3. Observations & Team Review Notes Before DB Import

1. **Main connectivity (`97.3%`):** `620` of `637` nodes form a single connected street network across Thakur Village. The remaining `4` tiny components (`5, 5, 4, 3` nodes) occur where peripheral roads cross outside the strict bounding box and re-enter elsewhere; `DijkstraRouter` cleanly returns `NO_ROUTE` rather than fabricating paths across gaps.
2. **Router interaction:** Because all `1,420` edges are `UNKNOWN` and `has_stairs`/`width_cm`/`slope_percent` are `NULL`, querying `POST /api/routes/calculate` with `avoidUnknown = false` returns paths with explicit `"UNKNOWN accessibility status (unverified)"` warnings and `verificationStatus = "UNVERIFIED"`, whereas `avoidUnknown = true` returns `NO_ROUTE` until field surveys are submitted and approved by an `ADMIN`.
3. **Approval required before import:** Per team rules, `osm_pilot_route_graph_import.sql` is staged only and should be imported only after Member 1 / Member 2 review and database backup.
