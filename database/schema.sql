
-- =====================================================
-- ACCESSABLE MUMBAI
-- Database Schema
-- Target: MySQL 8.0.46
-- =====================================================

CREATE DATABASE IF NOT EXISTS accessable_mumbai;

USE accessable_mumbai;


-- =====================================================
-- 1. USERS
-- =====================================================

CREATE TABLE users (
    user_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    name VARCHAR(120) NOT NULL,

    email VARCHAR(255) NOT NULL UNIQUE,

    password_hash VARCHAR(255) NOT NULL,

    role ENUM('USER', 'VOLUNTEER', 'ADMIN')
        NOT NULL DEFAULT 'USER',

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP

) ENGINE=InnoDB;


-- =====================================================
-- 2. PREFERENCES
-- =====================================================

CREATE TABLE preferences (
    user_id BIGINT PRIMARY KEY,

    step_free BOOLEAN NOT NULL DEFAULT TRUE,

    avoid_unknown BOOLEAN NOT NULL DEFAULT FALSE,

    min_width_cm DECIMAL(6,2),

    max_slope_percent DECIMAL(5,2),

    voice_assistance BOOLEAN NOT NULL DEFAULT FALSE,

    tactile_guidance BOOLEAN NOT NULL DEFAULT FALSE,

    audible_guidance BOOLEAN NOT NULL DEFAULT FALSE,

    high_contrast BOOLEAN NOT NULL DEFAULT FALSE,

    large_text BOOLEAN NOT NULL DEFAULT FALSE,

    visual_guidance BOOLEAN NOT NULL DEFAULT FALSE,

    vibration_guidance BOOLEAN NOT NULL DEFAULT FALSE,

    updated_at TIMESTAMP NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_preferences_user
        FOREIGN KEY (user_id)
        REFERENCES users(user_id)
        ON DELETE CASCADE,

    CONSTRAINT chk_preferences_width
        CHECK (min_width_cm IS NULL OR min_width_cm >= 0),

    CONSTRAINT chk_preferences_slope
        CHECK (max_slope_percent IS NULL OR max_slope_percent >= 0)

) ENGINE=InnoDB;


-- =====================================================
-- 3. PLACES
-- =====================================================

CREATE TABLE places (
    place_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    osm_id BIGINT UNIQUE,

    osm_type ENUM('NODE', 'WAY', 'RELATION'),

    name VARCHAR(255) NOT NULL,

    category VARCHAR(80) NOT NULL,

    address VARCHAR(500),

    latitude DECIMAL(10,7) NOT NULL,

    longitude DECIMAL(10,7) NOT NULL,

    source VARCHAR(80) NOT NULL DEFAULT 'OpenStreetMap',

    overall_accessibility_status
        ENUM('ACCESSIBLE', 'PARTIAL', 'INACCESSIBLE',
             'UNKNOWN', 'UNAVAILABLE')
        NOT NULL DEFAULT 'UNKNOWN',

    entrance_node_id BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_places_latitude
        CHECK (latitude BETWEEN -90 AND 90),

    CONSTRAINT chk_places_longitude
        CHECK (longitude BETWEEN -180 AND 180),

    INDEX idx_places_category (category),

    INDEX idx_places_coordinates (latitude, longitude)

) ENGINE=InnoDB;


-- =====================================================
-- 4. FACILITIES
-- =====================================================

CREATE TABLE facilities (
    facility_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    facility_name VARCHAR(120) NOT NULL UNIQUE,

    category VARCHAR(80) NOT NULL,

    description VARCHAR(500)

) ENGINE=InnoDB;


-- =====================================================
-- 5. PLACE_FACILITIES
-- =====================================================

CREATE TABLE place_facilities (
    place_id BIGINT NOT NULL,

    facility_id BIGINT NOT NULL,

    status ENUM('YES', 'NO', 'UNKNOWN',
                'PARTIAL', 'UNAVAILABLE')
        NOT NULL DEFAULT 'UNKNOWN',

    measured_value DECIMAL(10,2),

    unit VARCHAR(30),

    observed_at TIMESTAMP NULL,

    source_survey_id BIGINT,

    PRIMARY KEY (place_id, facility_id),

    CONSTRAINT fk_pf_place
        FOREIGN KEY (place_id)
        REFERENCES places(place_id),

    CONSTRAINT fk_pf_facility
        FOREIGN KEY (facility_id)
        REFERENCES facilities(facility_id),

    INDEX idx_pf_facility (facility_id)

) ENGINE=InnoDB;


-- =====================================================
-- 6. ROUTE_NODES
-- =====================================================

CREATE TABLE route_nodes (
    node_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    osm_node_id BIGINT UNIQUE,

    latitude DECIMAL(10,7) NOT NULL,

    longitude DECIMAL(10,7) NOT NULL,

    node_type VARCHAR(80),

    has_audible_signal BOOLEAN,

    has_traffic_signal BOOLEAN,

    has_tactile_warning BOOLEAN,

    landmark_description VARCHAR(500),

    CONSTRAINT chk_nodes_latitude
        CHECK (latitude BETWEEN -90 AND 90),

    CONSTRAINT chk_nodes_longitude
        CHECK (longitude BETWEEN -180 AND 180),

    INDEX idx_nodes_coordinates (latitude, longitude)

) ENGINE=InnoDB;


-- =====================================================
-- 7. ROUTE_EDGES
-- =====================================================

CREATE TABLE route_edges (
    edge_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    from_node BIGINT NOT NULL,

    to_node BIGINT NOT NULL,

    distance_m DECIMAL(10,2) NOT NULL,

    width_cm DECIMAL(7,2),

    slope_percent DECIMAL(6,2),

    has_stairs BOOLEAN,

    has_tactile_paving BOOLEAN,

    has_overhead_obstacle BOOLEAN,

    has_open_drain BOOLEAN,

    has_open_manhole BOOLEAN,

    surface_condition VARCHAR(100),

    is_blocked BOOLEAN,

    accessibility_status
        ENUM('ACCESSIBLE', 'PARTIAL', 'INACCESSIBLE',
             'UNKNOWN', 'UNAVAILABLE')
        NOT NULL DEFAULT 'UNKNOWN',

    source_survey_id BIGINT,

    observed_at TIMESTAMP NULL,

    CONSTRAINT fk_edges_from
        FOREIGN KEY (from_node)
        REFERENCES route_nodes(node_id),

    CONSTRAINT fk_edges_to
        FOREIGN KEY (to_node)
        REFERENCES route_nodes(node_id),

    CONSTRAINT chk_edges_not_self
        CHECK (from_node <> to_node),

    CONSTRAINT chk_edges_distance
        CHECK (distance_m > 0),

    CONSTRAINT chk_edges_width
        CHECK (width_cm IS NULL OR width_cm >= 0),

    CONSTRAINT chk_edges_slope
        CHECK (slope_percent IS NULL OR slope_percent >= 0),

    INDEX idx_edges_from (from_node),

    INDEX idx_edges_to (to_node),

    INDEX idx_edges_accessibility (accessibility_status)

) ENGINE=InnoDB;


-- =====================================================
-- 8. BARRIERS
-- =====================================================

CREATE TABLE barriers (
    barrier_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    user_id BIGINT NOT NULL,

    place_id BIGINT,

    edge_id BIGINT,

    node_id BIGINT,

    barrier_type VARCHAR(100) NOT NULL,

    description VARCHAR(1000) NOT NULL,

    latitude DECIMAL(10,7) NOT NULL,

    longitude DECIMAL(10,7) NOT NULL,

    status ENUM('PENDING', 'APPROVED', 'REJECTED')
        NOT NULL DEFAULT 'PENDING',

    reported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_barrier_user
        FOREIGN KEY (user_id)
        REFERENCES users(user_id),

    CONSTRAINT fk_barrier_place
        FOREIGN KEY (place_id)
        REFERENCES places(place_id),

    CONSTRAINT fk_barrier_edge
        FOREIGN KEY (edge_id)
        REFERENCES route_edges(edge_id),

    CONSTRAINT fk_barrier_node
        FOREIGN KEY (node_id)
        REFERENCES route_nodes(node_id),

    CONSTRAINT chk_barrier_target
        CHECK (
            (place_id IS NOT NULL) +
            (edge_id IS NOT NULL) +
            (node_id IS NOT NULL) = 1
        ),

    CONSTRAINT chk_barrier_latitude
        CHECK (latitude BETWEEN -90 AND 90),

    CONSTRAINT chk_barrier_longitude
        CHECK (longitude BETWEEN -180 AND 180),

    INDEX idx_barriers_status (status),

    INDEX idx_barriers_user (user_id)

) ENGINE=InnoDB;


-- =====================================================
-- 9. SURVEY_SUBMISSIONS
-- =====================================================

CREATE TABLE survey_submissions (
    survey_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    submission_uuid CHAR(36) NOT NULL UNIQUE,

    user_id BIGINT NOT NULL,

    place_id BIGINT,

    edge_id BIGINT,

    node_id BIGINT,

    survey_type ENUM('PLACE', 'EDGE', 'NODE') NOT NULL,

    payload JSON NOT NULL,

    status ENUM('PENDING', 'APPROVED', 'REJECTED')
        NOT NULL DEFAULT 'PENDING',

    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    reviewed_by BIGINT,

    reviewed_at TIMESTAMP NULL,

    review_notes VARCHAR(1000),

    CONSTRAINT fk_survey_user
        FOREIGN KEY (user_id)
        REFERENCES users(user_id),

    CONSTRAINT fk_survey_place
        FOREIGN KEY (place_id)
        REFERENCES places(place_id),

    CONSTRAINT fk_survey_edge
        FOREIGN KEY (edge_id)
        REFERENCES route_edges(edge_id),

    CONSTRAINT fk_survey_node
        FOREIGN KEY (node_id)
        REFERENCES route_nodes(node_id),

    CONSTRAINT fk_survey_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES users(user_id),

    CONSTRAINT chk_survey_target
        CHECK (
            (survey_type = 'PLACE'
                AND place_id IS NOT NULL
                AND edge_id IS NULL
                AND node_id IS NULL)
            OR
            (survey_type = 'EDGE'
                AND place_id IS NULL
                AND edge_id IS NOT NULL
                AND node_id IS NULL)
            OR
            (survey_type = 'NODE'
                AND place_id IS NULL
                AND edge_id IS NULL
                AND node_id IS NOT NULL)
        ),

    INDEX idx_survey_user (user_id),

    INDEX idx_survey_status (status)

) ENGINE=InnoDB;


-- =====================================================
-- 10. VERIFICATIONS
-- =====================================================

CREATE TABLE verifications (
    verification_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    barrier_id BIGINT NOT NULL,

    reviewer_id BIGINT NOT NULL,

    decision ENUM('APPROVED', 'REJECTED') NOT NULL,

    remarks VARCHAR(1000),

    verified_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_verification_barrier
        FOREIGN KEY (barrier_id)
        REFERENCES barriers(barrier_id),

    CONSTRAINT fk_verification_reviewer
        FOREIGN KEY (reviewer_id)
        REFERENCES users(user_id),

    INDEX idx_verification_barrier (barrier_id),

    INDEX idx_verification_reviewer (reviewer_id)

) ENGINE=InnoDB;


-- =====================================================
-- 11. AUDIT_LOGS
-- =====================================================

CREATE TABLE audit_logs (
    log_id BIGINT PRIMARY KEY AUTO_INCREMENT,

    user_id BIGINT,

    action VARCHAR(120) NOT NULL,

    entity_type VARCHAR(100) NOT NULL,

    entity_id BIGINT,

    details JSON,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_user
        FOREIGN KEY (user_id)
        REFERENCES users(user_id)
        ON DELETE SET NULL,

    INDEX idx_audit_user (user_id),

    INDEX idx_audit_entity (entity_type, entity_id),

    INDEX idx_audit_created (created_at)

) ENGINE=InnoDB;


-- =====================================================
-- ADD CIRCULAR RELATIONSHIPS AFTER TABLE CREATION
-- =====================================================

ALTER TABLE places
ADD CONSTRAINT fk_places_entrance_node
FOREIGN KEY (entrance_node_id)
REFERENCES route_nodes(node_id);

ALTER TABLE route_edges
ADD CONSTRAINT fk_edges_source_survey
FOREIGN KEY (source_survey_id)
REFERENCES survey_submissions(survey_id);

ALTER TABLE place_facilities
ADD CONSTRAINT fk_pf_source_survey
FOREIGN KEY (source_survey_id)
REFERENCES survey_submissions(survey_id);


-- =====================================================
-- END OF SCHEMA
-- =====================================================
