# AccessAble Mumbai - OSM Integration Test Report

## 1. Overview
This report records the integration of pilot-area OpenStreetMap place data into the AccessAble Mumbai MySQL database.

Database: accessable_mumbai
Target table: places
Database version: MySQL 8.0.46
Import date: 2026-12-26

## 2. Input files
- data/osm/raw/osm_pilot_raw.json
- data/osm/staging/osm_pilot_places_staging.json
- data/osm/staging/osm_category_mapping.json
- data/osm/staging/osm_pilot_places_import.json
- data/osm/staging/osm_pilot_places_import.sql

## 3. Pre-import checks
- Database backup created successfully.
- Backup file: backups/accessable_mumbai_pre_osm_import_20261226_134455.sql
- Backup size: 17,558 bytes.
- Backup contained 11 CREATE TABLE statements.
- Target places table was empty before import.
- Target table schema and constraints were inspected.
- Import-ready JSON contained 62 records.
- Duplicate OSM IDs in import-ready data: 0.
- Invalid records in import-ready data: 0.
- SQL file contained one INSERT statement and 62 data rows.

## 4. Import implementation
The generated SQL imports records into the places table using:
- OSM ID and OSM element type.
- Name and selected primary category.
- Coordinates.
- OpenStreetMap as the source.
- UNKNOWN accessibility status.
- NULL address and entrance_node_id where not provided.

The SQL uses a transaction and duplicate-key handling. Existing records with matching OSM IDs are not overwritten.

## 5. Post-import record verification

| Check | Actual result |
|---|---:|
| Total records | 62 |
| NODE records | 45 |
| WAY records | 17 |
| UNKNOWN accessibility status | 62 |
| Nature's Basket category | SUPERMARKET |
| Sanjeevani category | healthcare=clinic |

## 6. Data integrity audit

| Validation | Actual result |
|---|---:|
| Total records | 62 |
| Distinct OSM IDs | 62 |
| Missing OSM IDs | 0 |
| Missing names | 0 |
| Invalid coordinates | 0 |
| Unexpected sources | 0 |

## 7. Category distribution

| Category | Count |
|---|---:|
| ALCOHOL | 1 |
| APARTMENT | 1 |
| ATM | 3 |
| BANK | 12 |
| BUS_STATION | 1 |
| CAFE | 2 |
| CAR_REPAIR | 1 |
| CINEMA | 2 |
| CLOTHES | 1 |
| CONFECTIONERY | 1 |
| FAST_FOOD | 2 |
| FITNESS_CENTRE | 1 |
| HEALTHCARE | 1 |
| healthcare=clinic | 1 |
| HOSPITAL | 3 |
| LABORATORY | 1 |
| PARK | 13 |
| PASTRY | 1 |
| PHARMACY | 1 |
| PLACE_OF_WORSHIP | 2 |
| PLAYGROUND | 3 |
| POLICE | 1 |
| RESTAURANT | 4 |
| SCHOOL | 1 |
| SUPERMARKET | 2 |
| **Total** | **62** |

## 8. Accessibility data policy
All 62 places retain UNKNOWN accessibility status. OSM geographic data was not treated as proof of physical accessibility.

## 9. Result
The OSM places import and the recorded post-import database validations passed.

The 62 imported records have unique OSM IDs, valid coordinates, non-empty names and the expected OpenStreetMap source.

## 10. Scope limitations
This report covers the pilot-area places import only. It does not certify:
- Physical accessibility of the imported places.
- Completeness of all places in the pilot area.
- Road and pedestrian route-network integration.
- End-to-end frontend and backend API functionality.

## 11. Conclusion
The pilot OSM places dataset was successfully imported into the AccessAble Mumbai places table and passed the recorded integrity checks.
