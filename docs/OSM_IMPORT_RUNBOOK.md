# AccessAble Mumbai - OSM Places Import Runbook

## 1. Purpose
This runbook describes how to prepare, import, verify and recover the pilot-area OSM places dataset.

## 2. Environment
- Database: accessable_mumbai
- MySQL: 8.0.46
- Target table: places
- Project directory: ADV_JAVA_INTERNSHIP_PROJECT

## 3. Input files
- data/osm/raw/osm_pilot_raw.json
- data/osm/staging/osm_pilot_places_staging.json
- data/osm/staging/osm_category_mapping.json
- data/osm/staging/osm_pilot_places_import.json
- data/osm/staging/osm_pilot_places_import.sql

## 4. Backup before import
Create a database backup before any future import:

    $timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
    $backupPath = ".\backups\accessable_mumbai_pre_osm_import_$timestamp.sql"

    & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" `
        -u root -p `
        --single-transaction `
        --routines `
        --triggers `
        --events `
        --databases accessable_mumbai `
        --result-file="$backupPath"

    if ($LASTEXITCODE -ne 0) {
        throw "Database backup failed."
    }

    Write-Host "Backup created:" $backupPath

## 5. Import procedure
After creating and verifying the backup, run:

    & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" `
        -u root -p `
        -e "SOURCE C:/Users/TANISHKA/Desktop/ADV_JAVA_INTERNSHIP_PROJECT/data/osm/staging/osm_pilot_places_import.sql;"

Inspect any MySQL errors and verify the database before proceeding.

## 6. Post-import verification
Run these SQL queries:

    USE accessable_mumbai;

    SELECT COUNT(*) AS total_places FROM places;

    SELECT osm_type, COUNT(*) AS total
    FROM places
    GROUP BY osm_type;

    SELECT overall_accessibility_status, COUNT(*) AS total
    FROM places
    GROUP BY overall_accessibility_status;

## 7. Expected pilot results
- Total places: 62
- NODE records: 45
- WAY records: 17
- UNKNOWN accessibility status: 62
- Unique OSM IDs: 62

## 8. Recovery
If an import fails:
1. Stop further import attempts.
2. Inspect the MySQL error and current database state.
3. Confirm the exact backup and target database.
4. Obtain explicit approval before restoring.
5. Remember that a full database restore can replace newer data.
6. Verify the database after restoration.

Never restore a backup blindly.

## 9. Important rules
- Keep accessibility status UNKNOWN until independently verified.
- Preserve original OSM tags and IDs in source files.
- Do not overwrite existing place details during duplicate handling.
- Keep database backups outside Git.
- Never commit credentials or secrets.
- Keep Hibernate schema validation enabled.

## 10. Related documentation
- docs/DATA_PROVENANCE.md
- docs/INTEGRATION_TEST_REPORT.md
- docs/API.md
- docs/ARCHITECTURE.md
- docs/SRS.md
