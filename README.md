# AccessAble Mumbai V2.0 — Phase 0/1

Java 21 Maven multi-module scaffold for an accessibility mapping prototype focused on the Thakur Village pilot. It contains no fabricated accessibility observations and does not claim that any route is safe.

Modules: `accessable-core` (shared validation/tests), `accessable-web` (Spring Boot 3 Jakarta WAR, JSP/JSTL, Leaflet homepage and `/api/health`), and `survey-client` (small Java HTTP client placeholder).

## Windows PowerShell

Install JDK 21, Maven 3.9+, and MySQL 8. Run `mysql -u root -p < database/001_schema.sql` (or use Workbench), then set `$env:DB_URL`, `$env:DB_USER`, and `$env:DB_PASSWORD` without committing secrets. Build with `mvn clean verify`; run with `mvn -pl accessable-web spring-boot:run`. Check `http://localhost:8080/` and `/api/health`.

The schema has 11 entities and 20 FK associations. Surveys use strict XOR targeting for place/edge/node. Route nodes retain `source_survey_id` consistently with edges and place facilities, preserving provenance for crossings and entrances. Audit actor IDs are nullable and deliberately not FK-constrained so history can survive account removal. Circular foreign keys are added with `ALTER TABLE` after table creation.
