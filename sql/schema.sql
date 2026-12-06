-- Sylhet International Cricket Stadium (SICS) 3D Ticketing Schema (MySQL 8 / MariaDB 10.6+)
CREATE DATABASE IF NOT EXISTS sics_ticketing CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sics_ticketing;

CREATE TABLE IF NOT EXISTS matches (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(140) NOT NULL,
    format_type ENUM('BPL_T20', 'INTL_TEST', 'INTL_ODI', 'INTL_T20I') NOT NULL,
    match_date DATETIME NOT NULL,
    venue VARCHAR(120) NOT NULL DEFAULT 'Sylhet International Cricket Stadium'
);

CREATE TABLE IF NOT EXISTS stands (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    match_id BIGINT NOT NULL,
    code VARCHAR(40) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    price_bdt INT NOT NULL,
    compass_side VARCHAR(20) NOT NULL,
    UNIQUE KEY uq_match_stand (match_id, code),
    CONSTRAINT fk_stands_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS seats (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    match_id BIGINT NOT NULL,
    stand_id BIGINT NOT NULL,
    block_label VARCHAR(16) NOT NULL,
    row_label VARCHAR(8) NOT NULL,
    seat_number INT NOT NULL,
    pos_x DOUBLE NOT NULL,
    pos_y DOUBLE NOT NULL,
    pos_z DOUBLE NOT NULL,
    status ENUM('AVAILABLE', 'BOOKED') NOT NULL DEFAULT 'AVAILABLE',
    UNIQUE KEY uq_seat_loc (match_id, stand_id, block_label, row_label, seat_number),
    INDEX idx_seats_match_stand (match_id, stand_id),
    CONSTRAINT fk_seats_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_seats_stand FOREIGN KEY (stand_id) REFERENCES stands(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS bookings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    booking_ref VARCHAR(32) NOT NULL UNIQUE,
    match_id BIGINT NOT NULL,
    seat_id BIGINT NOT NULL,
    customer_name VARCHAR(100) NOT NULL,
    customer_phone VARCHAR(30) NOT NULL,
    price_paid_bdt INT NOT NULL,
    booked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_active_seat (match_id, seat_id),
    CONSTRAINT fk_bookings_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_seat FOREIGN KEY (seat_id) REFERENCES seats(id) ON DELETE CASCADE
);
