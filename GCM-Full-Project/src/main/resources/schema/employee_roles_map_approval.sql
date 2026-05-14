-- Run against gcm_proto after create_gcm_proto + full_schema (+ sample_data is fine).
USE gcm_proto;

-- Add role only if missing (safe to run multiple times).
SET @gcm_have_role := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'role');
SET @gcm_add_role := IF(@gcm_have_role = 0,
    'ALTER TABLE `user` ADD COLUMN role VARCHAR(40) NOT NULL DEFAULT ''EMPLOYEE''',
    'SELECT 1');
PREPARE gcm_stmt FROM @gcm_add_role;
EXECUTE gcm_stmt;
DEALLOCATE PREPARE gcm_stmt;

CREATE TABLE IF NOT EXISTS map_change_request (
    request_id INT AUTO_INCREMENT PRIMARY KEY,
    action_type ENUM('ADD_MAP', 'UPDATE_MAP', 'DELETE_MAP') NOT NULL,
    city_id INT NOT NULL,
    map_id INT NULL COMMENT 'NULL for new map requests',
    title VARCHAR(255) NULL,
    short_description TEXT NULL,
    map_image_path VARCHAR(512) NULL,
    requested_by INT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    reviewed_by INT NULL,
    reviewed_at DATETIME NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (city_id) REFERENCES cities(city_id),
    FOREIGN KEY (requested_by) REFERENCES user(user_id),
    FOREIGN KEY (reviewed_by) REFERENCES user(user_id)
);

CREATE TABLE IF NOT EXISTS customer_map_update_notice (
    notice_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    city_id INT NOT NULL,
    message VARCHAR(512) NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
    FOREIGN KEY (city_id) REFERENCES cities(city_id)
);

-- First supervisor account becomes MANAGER (use Team & roles in the app to assign others).
UPDATE `user` SET role = 'MANAGER' WHERE email = 'manager@gcm.com' LIMIT 1;

