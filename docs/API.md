# Initial API Contract

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register a user |
| POST | `/api/auth/login` | Authenticate a user |
| GET | `/api/places` | List places |
| GET | `/api/places/{id}` | Read place details |
| GET | `/api/places/search` | Search and filter places |
| POST | `/api/routes/calculate` | Calculate a route |
| POST | `/api/barriers` | Submit a barrier report |
| GET | `/api/barriers` | View published reports |
| POST | `/api/surveys` | Submit a volunteer survey |

## Implemented Phase 1 place API

`GET /api/places` returns demonstration places. Optional filters are `query` and `category`.

Examples:

```text
GET /api/places
GET /api/places?category=park
GET /api/places?query=clinic
GET /api/places/1
```

The current records are clearly demonstration data and will be replaced by database-backed OSM/imported records.

These contracts are initial team agreements and must be changed only after communication with all members.

## Phase 0 verification endpoint

`GET /api/system/info` returns project and pilot-area metadata. It is a backend smoke-test endpoint, not a final public feature.
