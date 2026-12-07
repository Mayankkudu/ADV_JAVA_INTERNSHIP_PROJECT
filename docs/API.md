# Initial API

`GET /api/health` returns `{ "status": "UP", "service": "accessable-web" }`. Future survey APIs must require exactly one target (`placeId`, `edgeId`, or `nodeId`) and preserve UUID, submitter, timestamp, and evidence provenance.
