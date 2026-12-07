# Architecture

The application uses a layered Spring Boot web module, a shared Core Java module, and a separate console survey client.

```text
Browser -> Controller/REST -> Service -> Repository/DAO -> MySQL
                         \-> Core routing and accessibility algorithms
Survey client -> TCP survey service (later)
```

JPA is intended for normal persistence. JDBC will be used for batch OSM imports and advanced JDBC demonstrations. Public map tiles use Leaflet with OpenStreetMap attribution.
