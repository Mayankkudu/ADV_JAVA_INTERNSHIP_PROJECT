# AccessAble Mumbai — Route Graph Import Contract (Member 1 ↔ Member 2)

> Shared data contract for populating `route_nodes`, `route_edges`, and optional `places.entrance_node_id` in MySQL 8.0 (`database/schema.sql`) so `RouteCalculationService` and `DijkstraRouter` operate deterministically and honestly.

---

## 1. Core Principles

1. **OSM does not prove accessibility:** All imported pedestrian nodes and edges from OpenStreetMap must default to `accessibility_status = 'UNKNOWN'` and leave unmeasured physical attributes (`width_cm`, `slope_percent`, `has_stairs`, `has_tactile_paving`, etc.) as `NULL` unless explicitly verified from an approved survey or authoritative source.
2. **No fabricated values:** Never default missing `width_cm`, `slope_percent`, `has_stairs`, or `accessibility_status` to accessible values (`ACCESSIBLE`, `false`, `150 cm`, `0%`).
3. **Directionality:** `route_edges` in `database/schema.sql` models **directed** edges (`from_node -> to_node`).
   - **Two-way paths:** Insert **two** directed rows: `(from_node = A, to_node = B)` and `(from_node = B, to_node = A)`.
   - **One-way paths:** Insert **one** directed row `(from_node = A, to_node = B)`.
4. **Java validation parity:** Because `MySQL 8.0.4-rc-log` parses but ignores SQL `CHECK` constraints, any import tool/script **and** Java service must validate all coordinate bounds, non-self-loop edges, positive `distance_m`, and non-negative numeric ranges prior to commit.

---

## 2. `route_nodes` Import Schema & Rules

| Column | SQL Type | Required | Validation / Semantics |
|---|---|---|---|
| `node_id` | `BIGINT AUTO_INCREMENT` | Auto (PK) | Surrogate primary key; never supplied externally |
| `osm_node_id` | `BIGINT UNIQUE` | Optional (Recommended for OSM) | Used for idempotent upsert/deduplication (`ON DUPLICATE KEY` / lookup) |
| `latitude` | `DECIMAL(10,7)` | **Required** | Must satisfy `-90.0000000 <= latitude <= 90.0000000` (Pilot area: `19.200000..19.213000`) |
| `longitude` | `DECIMAL(10,7)` | **Required** | Must satisfy `-180.0000000 <= longitude <= 180.0000000` (Pilot area: `72.868000..72.881000`) |
| `node_type` | `VARCHAR(80)` | Optional | Recommended standardized values: `INTERSECTION`, `CROSSING`, `ENTRANCE`, `RAMP_START`, `RAMP_END`, `ELEVATOR`, `TRANSIT_STOP`, `WAYPOINT`, `OTHER` |
| `has_audible_signal` | `BOOLEAN` (`TINYINT(1)`) | Optional (`NULL` if unknown) | `TRUE`/`FALSE`; leave `NULL` when unverified |
| `has_traffic_signal` | `BOOLEAN` (`TINYINT(1)`) | Optional (`NULL` if unknown) | `TRUE`/`FALSE`; leave `NULL` when unverified |
| `has_tactile_warning` | `BOOLEAN` (`TINYINT(1)`) | Optional (`NULL` if unknown) | `TRUE`/`FALSE`; leave `NULL` when unverified |
| `landmark_description` | `VARCHAR(500)` | Optional | Human-readable landmark used in blind/low-vision text directions |

---

## 3. `route_edges` Import Schema & Rules

| Column | SQL Type | Required | Validation / Semantics |
|---|---|---|---|
| `edge_id` | `BIGINT AUTO_INCREMENT` | Auto (PK) | Surrogate primary key |
| `from_node` | `BIGINT` | **Required** | Must reference an existing `route_nodes.node_id` |
| `to_node` | `BIGINT` | **Required** | Must reference an existing `route_nodes.node_id`; **must satisfy `from_node <> to_node`** |
| `distance_m` | `DECIMAL(10,2)` | **Required** | Must satisfy **`distance_m > 0`** (Haversine or geometry segment length in meters) |
| `width_cm` | `DECIMAL(7,2)` | Optional (`NULL` if unknown) | When present, `width_cm >= 0` |
| `slope_percent` | `DECIMAL(6,2)` | Optional (`NULL` if unknown) | When present, `0 <= slope_percent <= 100` |
| `has_stairs` | `BOOLEAN` | Optional (`NULL` if unknown) | `TRUE` if steps exist; `FALSE` if verified step-free; `NULL` if unverified |
| `has_tactile_paving` | `BOOLEAN` | Optional (`NULL` if unknown) | `TRUE`/`FALSE`; `NULL` if unverified |
| `has_overhead_obstacle` | `BOOLEAN` | Optional (`NULL` if unknown) | `TRUE` emits overhead hazard warning in `RouteResult.warnings` |
| `has_open_drain` | `BOOLEAN` | Optional (`NULL` if unknown) | `TRUE` emits open drain warning in `RouteResult.warnings` |
| `has_open_manhole` | `BOOLEAN` | Optional (`NULL` if unknown) | `TRUE` emits open manhole warning in `RouteResult.warnings` |
| `surface_condition` | `VARCHAR(100)` | Optional | e.g., `paved`, `concrete`, `interlocking_paver`, `unpaved` |
| `is_blocked` | `BOOLEAN` | Optional (`NULL`/`FALSE` default) | `TRUE` excludes edge unconditionally in `DijkstraRouter` |
| `accessibility_status` | `ENUM('ACCESSIBLE','PARTIAL','INACCESSIBLE','UNKNOWN','UNAVAILABLE')` | **Required** | Default **`'UNKNOWN'`** for unverified OSM imports; `UNAVAILABLE`/`INACCESSIBLE` are excluded |
| `source_survey_id` | `BIGINT` | Optional (`NULL` for OSM) | FK -> `survey_submissions.survey_id`; populated only upon `ADMIN` survey approval |
| `observed_at` | `TIMESTAMP` | Optional | Timestamp of verified observation |

---

## 4. Place-to-Graph Linkage & Runtime Behavior

- **`places.entrance_node_id` (optional FK -> `route_nodes.node_id`):**
  - When set on a place, `POST /api/routes/calculate` (`startPlaceId` / `endPlaceId`) routes directly from/to that `entrance_node_id`.
  - When `NULL`, `RouteCalculationService` resolves the nearest `route_nodes` entry by Haversine distance.
- **`avoidUnknown` preference behavior in `DijkstraRouter`:**
  - `avoidUnknown = false`: edges with `accessibility_status = 'UNKNOWN'` (or `NULL` `has_stairs`/`width_cm`/`slope_percent`) remain traversable and add explicit unverified warnings; `RouteResult.verificationStatus` is `"UNVERIFIED"` or `"PARTIALLY_VERIFIED"`.
  - `avoidUnknown = true`: edges with `accessibility_status = 'UNKNOWN'`, or missing `has_stairs` (when `stepFree=true`), missing `width_cm` (when `minWidthCm` is set), or missing `slope_percent` (when `maxSlopePercent` is set) are excluded.
- **Empty / disconnected graph:** Returns `200 OK` with `routeFound: false` and `verificationStatus: "NO_ROUTE"`.

---

## 5. Recommended Staging JSON Shape (For Member 1 Importer)

```json
{
  "nodes": [
    {
      "osmNodeId": 123456789,
      "latitude": 19.2059442,
      "longitude": 72.8745916,
      "nodeType": "CROSSING",
      "landmarkDescription": "Thakur Village Main Crossing",
      "hasAudibleSignal": null,
      "hasTrafficSignal": null,
      "hasTactileWarning": null
    }
  ],
  "edges": [
    {
      "fromOsmNodeId": 123456789,
      "toOsmNodeId": 987654321,
      "bidirectional": true,
      "distanceMeters": 42.50,
      "surfaceCondition": "paved",
      "accessibilityStatus": "UNKNOWN",
      "hasStairs": null,
      "widthCm": null,
      "slopePercent": null
    }
  ]
}
```
*(When `"bidirectional": true`, the SQL generator/importer must emit both directed `(from -> to)` and `(to -> from)` rows into `route_edges` inside one transaction.)*
