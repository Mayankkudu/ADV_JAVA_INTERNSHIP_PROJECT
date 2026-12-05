# AccessAble Mumbai

Community-driven accessibility mapping and intelligent urban navigation for Thakur Village, Kandivali East, Mumbai.

## Current baseline

- Java 21 and Maven multi-module project
- Spring Boot web module with a health endpoint
- Core module for shared models and algorithms
- Survey client module reserved for TCP/UDP demonstrations
- Initial MySQL schema and project documentation

## Build and run

```powershell
mvn clean verify
mvn -pl accessable-web spring-boot:run
```

Then open `http://localhost:8080/` and `http://localhost:8080/actuator/health`.

The pilot bounding box is 19.200000,72.868000 to 19.213000,72.881000. Geographical coordinates are real OSM locations; accessibility observations must be verified or explicitly marked as demonstration data.

## Modules

- `accessable-core`: shared domain models and algorithms
- `accessable-web`: Spring Boot web application and APIs
- `survey-client`: console survey/networking client

## Team rule

Use `develop` for integration and feature branches for individual work. Do not commit passwords, fabricated observations, generated build files, or unverified claims.
