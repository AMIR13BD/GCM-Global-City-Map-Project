-- Pending city additions and edits from employees until a content manager or manager approves.
USE gcm_proto;

CREATE TABLE IF NOT EXISTS city_change_request (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    action_type ENUM('ADD_CITY', 'UPDATE_CITY') NOT NULL,
    city_id INT NULL COMMENT 'Target city for UPDATE; NULL for ADD_CITY',
    new_city_name VARCHAR(255) NOT NULL COMMENT 'Name for new city, or proposed name after update',
    latitude DECIMAL(10,7) NULL,
    longitude DECIMAL(10,7) NULL,
    requested_by INT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (city_id) REFERENCES cities(city_id),
    FOREIGN KEY (requested_by) REFERENCES user(user_id),
    FOREIGN KEY (reviewed_by) REFERENCES user(user_id)
);
