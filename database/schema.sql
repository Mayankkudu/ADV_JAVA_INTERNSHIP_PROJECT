CREATE DATABASE IF NOT EXISTS accessable_mumbai;
USE accessable_mumbai;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('USER','VOLUNTEER','ADMIN') NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS places (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    osm_id BIGINT UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(80),
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    source VARCHAR(80) NOT NULL DEFAULT 'OpenStreetMap',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_places_category (category),
    INDEX idx_places_coordinates (latitude, longitude)
);

CREATE TABLE IF NOT EXISTS facilities (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    place_id BIGINT NOT NULL,
    facility_type VARCHAR(80) NOT NULL,
    status ENUM('YES','NO','UNKNOWN','PARTIAL') NOT NULL DEFAULT 'UNKNOWN',
    observation_date DATE,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (place_id) REFERENCES places(id)
);

CREATE TABLE IF NOT EXISTS barrier_reports (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    reported_by BIGINT NOT NULL,
    description VARCHAR(1000) NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (reported_by) REFERENCES users(id)
);
