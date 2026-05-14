-- Create database and prototype tables (required to run GCM)
CREATE DATABASE IF NOT EXISTS gcm_proto;
USE gcm_proto;

-- Prototype tables
CREATE TABLE IF NOT EXISTS cities (
    city_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS maps (
    map_id INT AUTO_INCREMENT PRIMARY KEY,
    city_id INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    short_description TEXT,
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

CREATE TABLE IF NOT EXISTS city_price (
    city_id INT PRIMARY KEY,
    one_time_price DECIMAL(10,2) NOT NULL DEFAULT 0,
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

CREATE TABLE IF NOT EXISTS user (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL
);
