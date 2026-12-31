-- ============================================================================
-- AccessAble Mumbai — Master Accessibility Facilities Catalogue Seed
-- Target Engine : MySQL 8.0 (InnoDB, utf8mb4)
-- Target Table  : accessable_mumbai.facilities
--
-- RULES:
-- 1. Populates standardized facility type definitions ONLY.
-- 2. Inserts ZERO place_facilities rows and makes NO place-level accessibility
--    claims. Place observations remain unrecorded (200 []) until verified.
-- 3. Idempotent via UNIQUE(facility_name): re-running produces zero duplicates
--    and preserves any existing admin-customized category/description values.
-- ============================================================================

USE accessable_mumbai;

START TRANSACTION;

INSERT INTO facilities (facility_name, category, description)
VALUES
    -- MOBILITY
    ('Step-Free Entrance', 'MOBILITY', 'Main or clearly marked public entrance without stairs or raised threshold steps.'),
    ('Wheelchair Ramp', 'MOBILITY', 'Dedicated ramp providing step-free level change access at entrance or interior transitions.'),
    ('Accessible Elevator / Lift', 'MOBILITY', 'Working passenger lift sized and positioned for wheelchair/mobility-aid users.'),
    ('Accessible Restroom', 'MOBILITY', 'Restroom stall with sufficient turning space, grab bars, and step-free entry.'),
    ('Handrails', 'MOBILITY', 'Continuous sturdy handrails along ramps, stairs, or sloped walkways.'),
    ('Wide Doorway (>= 90 cm)', 'MOBILITY', 'Clear doorway width of at least 90 cm permitting wheelchair or walker passage.'),
    ('Accessible Parking', 'MOBILITY', 'Designated accessible parking bay with adjacent clear transfer space.'),
    ('Seating / Rest Area', 'MOBILITY', 'Available benches or resting points for visitors with limited stamina.'),

    -- VISION
    ('Tactile Paving', 'VISION', 'Tactile ground surface indicators guiding blind or low-vision pedestrians.'),
    ('Audible Crossing Signal', 'VISION', 'Pedestrian crossing equipped with functional acoustic/audible indicator tones.'),
    ('Braille Signage', 'VISION', 'Tactile or Braille signage identifying rooms, floors, restrooms, or key facilities.'),
    ('High-Contrast Markings', 'VISION', 'High-contrast edge strips on stairs, glass doors, or curb transitions.'),
    ('Audio Announcements', 'VISION', 'Spoken public announcements for transit arrivals, queues, or floor changes.'),
    ('Adequate Lighting', 'VISION', 'Consistent, glare-free illumination across entrances, corridors, and pathways.'),

    -- HEARING
    ('Visual Alert System', 'HEARING', 'Visual flashing beacons or screen alerts complementing audible alarms or announcements.'),
    ('Hearing Loop / Assistive Listening', 'HEARING', 'Induction loop or assistive listening system available at counters or halls.'),
    ('Captioned / Visual Display', 'HEARING', 'Visual information boards or captioned displays for announcements and directions.'),

    -- COGNITIVE
    ('Clear Wayfinding Signage', 'COGNITIVE', 'Simple, consistent directional signs with recognizable icons and plain labels.'),
    ('Quiet / Low-Sensory Space', 'COGNITIVE', 'Designated calm waiting or rest area with reduced noise and visual clutter.'),

    -- GENERAL
    ('Trained Staff Assistance', 'GENERAL', 'On-site staff available and trained to provide respectful accessibility assistance.')
ON DUPLICATE KEY UPDATE
    facility_name = VALUES(facility_name);

COMMIT;
