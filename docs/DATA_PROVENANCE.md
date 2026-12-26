# OpenStreetMap Data Provenance

## Project
AccessAble Mumbai

## Data source
OpenStreetMap (OSM) data obtained through the Overpass API.

Source: https://www.openstreetmap.org/
Overpass Turbo: https://overpass-turbo.eu/
Licence: Open Database Licence (ODbL) 1.0.
Attribution: © OpenStreetMap contributors.

## Pilot area
Thakur Village, Kandivali East, Mumbai.

Bounding box:
- South: 19.200000
- West: 72.868000
- North: 19.213000
- East: 72.881000

## Extraction details
- OSM data timestamp: 2026-12-26T07:23:59Z
- Raw source file: data/osm/raw/osm_pilot_raw.json
- Staging file: data/osm/staging/osm_pilot_places_staging.json
- Import-ready file: data/osm/staging/osm_pilot_places_import.json
- SQL import file: data/osm/staging/osm_pilot_places_import.sql

## Dataset summary
- Imported places: 62
- OSM nodes: 45
- OSM ways: 17
- Distinct original category tags: 27
- Original category tags across records: 64

The selected records use representative coordinates within the pilot bounding box. Closed-way geometries were processed using their calculated centroids.

A large relation candidate and a way whose representative coordinate was outside the pilot area were excluded.

## Data preservation
The staging and import-ready JSON files preserve:
- OSM ID
- OSM element type
- Place name
- Original category tags
- Full original OSM tags
- Latitude and longitude
- Data source
- Accessibility status

The import-ready JSON additionally contains the selected primary database category.

The MySQL places table stores the selected primary category. The full original OSM tags and original category arrays are retained in the JSON files and are not separate columns in the current places table.

## Category mapping
The mapping file is:
data/osm/staging/osm_category_mapping.json

It maps original OSM key/value categories to the primary category used in the places table.

Two multi-category records received explicit primary-category decisions:
- Nature's Basket (OSM ID 2097757621): SUPERMARKET
- Sanjeevani Endoscopy Centre (OSM ID 8959220642): healthcare=clinic

Original categories remain preserved in the JSON data.

## Accessibility limitations
OpenStreetMap geographic information does not independently verify physical accessibility.

All 62 imported places have:
overall_accessibility_status = UNKNOWN

No ramps, lifts, entrance widths, slopes, step-free access or other accessibility features have been assumed or invented.

Accessibility status must only be updated after reliable verification.

## Refresh policy
Future OSM refreshes must preserve OSM IDs and types, retain source provenance, validate category mappings and coordinates, and use a reviewed idempotent import process.

## Attribution
© OpenStreetMap contributors. Data is available under the Open Database Licence (ODbL) 1.0.
