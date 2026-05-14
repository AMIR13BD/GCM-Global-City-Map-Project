-- GCM Full Project - additional schema (run against same DB as prototype: gcm_proto)
-- Prototype already has: cities, maps, city_price, user

-- City version: each city has a version; publishing requires content manager approval
CREATE TABLE IF NOT EXISTS city_version (
    city_id INT PRIMARY KEY,
    version INT NOT NULL DEFAULT 1,
    approved_at DATETIME NULL,
    approved_by INT NULL,
    FOREIGN KEY (city_id) REFERENCES cities(city_id),
    FOREIGN KEY (approved_by) REFERENCES user(user_id)
);

-- Points of interest on a map
CREATE TABLE IF NOT EXISTS poi (
    poi_id INT AUTO_INCREMENT PRIMARY KEY,
    map_id INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    location_x DOUBLE NOT NULL,
    location_y DOUBLE NOT NULL,
    category VARCHAR(100) NOT NULL,
    description TEXT,
    `accessible` TINYINT(1) DEFAULT 0,
    FOREIGN KEY (map_id) REFERENCES maps(map_id)
);

-- Tours (recommended routes) per city
CREATE TABLE IF NOT EXISTS tour (
    tour_id INT AUTO_INCREMENT PRIMARY KEY,
    city_id INT NOT NULL,
    description TEXT,
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

-- Tour stops: ordered list of POIs with recommended time per stop
CREATE TABLE IF NOT EXISTS tour_stop (
    tour_id INT NOT NULL,
    poi_id INT NOT NULL,
    order_idx INT NOT NULL,
    recommended_minutes INT NOT NULL DEFAULT 0,
    PRIMARY KEY (tour_id, order_idx),
    FOREIGN KEY (tour_id) REFERENCES tour(tour_id),
    FOREIGN KEY (poi_id) REFERENCES poi(poi_id)
);

-- Customers (separate from internal user table)
CREATE TABLE IF NOT EXISTS customer (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(50),
    email VARCHAR(255) NOT NULL,
    card_number VARCHAR(19) NOT NULL DEFAULT '',
    card_expiry VARCHAR(7) NOT NULL DEFAULT '',
    card_cvv VARCHAR(3) NOT NULL DEFAULT '',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- Purchase: one-time or subscription
CREATE TABLE IF NOT EXISTS purchase (
    purchase_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    city_id INT NOT NULL,
    purchase_type ENUM('ONETIME', 'SUBSCRIPTION') NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    purchase_date DATETIME DEFAULT CURRENT_TIMESTAMP,
    subscription_end_date DATETIME NULL,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

-- Daily stats for reports (per city per day)
CREATE TABLE IF NOT EXISTS daily_stats (
    stat_id INT AUTO_INCREMENT PRIMARY KEY,
    stat_date DATE NOT NULL,
    city_id INT NOT NULL,
    one_time_purchases INT DEFAULT 0,
    new_subscriptions INT DEFAULT 0,
    renewals INT DEFAULT 0,
    views INT DEFAULT 0,
    downloads INT DEFAULT 0,
    UNIQUE KEY (stat_date, city_id),
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

-- Support tickets (customer questions/complaints; bot or human)
CREATE TABLE IF NOT EXISTS support_ticket (
    ticket_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    message TEXT NOT NULL,
    bot_response TEXT NULL,
    forwarded_to_rep TINYINT(1) DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id)
);

-- Reminder queue (one row per purchase after in-app renewal reminder sent; window is 7 days before end)
CREATE TABLE IF NOT EXISTS subscription_reminder (
    reminder_id INT AUTO_INCREMENT PRIMARY KEY,
    purchase_id INT NOT NULL,
    reminder_sent_at DATETIME NULL,
    FOREIGN KEY (purchase_id) REFERENCES purchase(purchase_id)
);

-- Pending catalog (city) price changes: content manager submits, manager approves into city_price
CREATE TABLE IF NOT EXISTS city_price_change_request (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    city_id INT NOT NULL,
    new_one_time_price DECIMAL(10,2) NULL,
    new_subscription_price DECIMAL(10,2) NULL,
    requested_by INT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- Subscription price columns (ignore "Duplicate column" if already run)
ALTER TABLE city_price ADD COLUMN subscription_price DECIMAL(10,2) DEFAULT 0;
ALTER TABLE city_price ADD COLUMN subscription_max_months INT DEFAULT 6;

-- Map image (path or URL) - "add your own map pic"
ALTER TABLE maps ADD COLUMN map_image_path VARCHAR(512) NULL;
