# Day 3 Verification Report — AccessAble Mumbai

## 1. Objective

Verify the database-to-backend connection, backend API endpoints, frontend map integration, and application stability after completing the Day 1 and Day 2 foundation.

## 2. Environment

- Project: AccessAble Mumbai
- Branch: feature/backend-foundation
- Java: 21.0.10
- Spring Boot: 3.4.1
- Hibernate ORM: 6.6.4.Final
- MySQL: 8.0.46
- Application port: 8080
- Database: accessable_mumbai
- Pilot area: Thakur Village, Kandivali East, Mumbai

## 3. Database Verification

- All 11 expected database tables were present.
- Database schema and backend entity mappings were reviewed.
- Application database account login was successful.
- Application account had SELECT, INSERT, UPDATE and DELETE privileges on accessable_mumbai.
- The places table contained 62 imported OSM records.
- All 62 records retained accessibility status UNKNOWN.
- Facilities, place_facilities, route_nodes and route_edges were empty at the time of verification.

## 4. Build and Automated Tests

Command:

    mvn -pl accessable-core,accessable-web install

Result: BUILD SUCCESS

- Core tests: 7 passed
- Web tests: 40 passed
- Total tests passed: 47
- Failures: 0
- Errors: 0

## 5. Application Startup and Database Connectivity

Command:

    mvn -pl accessable-web spring-boot:run

Result: Application started successfully.

Verified:
- Spring Boot application started on port 8080.
- Tomcat started successfully.
- 11 JPA repository interfaces were detected.
- Hibernate EntityManagerFactory initialized.
- HikariCP connected successfully to MySQL 8.0.46.
- No application startup failure was observed.

Health endpoint:

    GET http://localhost:8080/actuator/health

Result: UP

## 6. Backend API Verification

### 6.1 List places

Endpoint:

    GET /api/places

Result:
- Successfully returned 62 place records.
- Records included ID, name, category, latitude, longitude and accessibility status.

### 6.2 Retrieve an individual place

Endpoint:

    GET /api/places/39

Result:
- HTTP request succeeded.
- Returned Akurli Maternity Home.
- Category: HOSPITAL
- Accessibility status: UNKNOWN

### 6.3 Non-existent place

Endpoint:

    GET /api/places/999999

Result:
- HTTP 404 Not Found.
- Expected not-found behaviour observed.

## 7. Frontend Verification

Manually verified in the browser:
- Homepage loaded successfully.
- Map was visible.
- Imported place markers were displayed.
- Clicking a marker displayed its information popup.

## 8. Application Shutdown

The application was stopped using Ctrl+C.

Observed:
- Tomcat graceful shutdown completed.
- JPA EntityManagerFactory closed successfully.
- HikariCP connection pool shut down successfully.
- Maven reported BUILD SUCCESS.

## 9. Git Verification

Command:

    git status -sb

Result:

    ## feature/backend-foundation...origin/feature/backend-foundation

The working tree was clean before creating this report.

## 10. Findings and Limitations

- OSM records represent discovered places and do not establish physical accessibility.
- All imported place accessibility statuses remain UNKNOWN.
- The facilities and place_facilities tables were empty during verification.
- Route nodes and route edges had not yet been populated.
- The API and map checks confirm basic integration, not complete end-to-end validation of every application feature.
- The category value healthcare=clinic was observed and should be reviewed during data-quality work.
- Similar names and nearby coordinates should be reviewed using OSM type and ID before any deduplication.
- No accessibility claims should be inferred from OSM categories or place names.

## 11. Conclusion

The Day 3 core integration verification was successful.

The application built successfully, all 47 automated tests passed, the backend connected to MySQL, the places API returned the imported records, invalid place lookup returned HTTP 404, and the frontend map displayed place markers with working information popups.

Further work remains for route-network data, facilities integration, accessibility verification and broader application testing.

---
Report date: 27 December 2026
