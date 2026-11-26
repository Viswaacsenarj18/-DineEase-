-- =====================================================================
-- DineEase – MySQL schema (OPTIONAL)
-- The app creates these tables automatically (spring.jpa.hibernate.ddl-auto=update).
-- Use this file only if you prefer to create the database manually.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS dineease_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE dineease_db;

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(80)  NOT NULL UNIQUE,
    email         VARCHAR(120) NOT NULL UNIQUE,
    password      VARCHAR(100) NOT NULL,
    `role`        VARCHAR(20)  NOT NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS dining_tables (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    table_number  VARCHAR(20)  NOT NULL UNIQUE,
    capacity      INT          NOT NULL,
    location      VARCHAR(30)  NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE'   -- AVAILABLE | OUT_OF_SERVICE
);

CREATE TABLE IF NOT EXISTS customers (
    id     BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name   VARCHAR(80)  NOT NULL,
    email  VARCHAR(120) NOT NULL UNIQUE,
    phone  VARCHAR(20)  NOT NULL,
    notes  VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS reservations (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id       BIGINT       NOT NULL,
    table_id          BIGINT       NOT NULL,
    reservation_date  DATE         NOT NULL,
    start_time        TIME         NOT NULL,
    duration_minutes  INT          NOT NULL DEFAULT 90,
    guests            INT          NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING', -- PENDING|CONFIRMED|SEATED|COMPLETED|CANCELLED
    special_request   VARCHAR(255),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_res_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_res_table    FOREIGN KEY (table_id)    REFERENCES dining_tables (id),
    INDEX idx_res_date (reservation_date),
    INDEX idx_res_table_date (table_id, reservation_date)
);

-- ---------- optional sample data ----------
INSERT INTO dining_tables (table_number, capacity, location) VALUES
 ('T1', 2, 'Indoor'), ('T2', 4, 'Indoor'), ('T3', 4, 'Outdoor'), ('T4', 6, 'Rooftop'), ('T5', 10, 'Private Room');
INSERT INTO customers (name, email, phone, notes) VALUES
 ('Arun Kumar', 'arun@example.com', '9876543210', 'Prefers window seat'),
 ('Priya Sharma', 'priya@example.com', '9123456780', 'Vegetarian');
