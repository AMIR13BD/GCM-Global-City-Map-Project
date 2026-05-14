package full.server.db;

import server.db.DB;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Ensures approval-queue tables exist without running batch migrations.
 * No FOREIGN KEY clauses so CREATE cannot fail due to FK or table ordering.
 */
public final class ApprovalQueueSchema {

    private ApprovalQueueSchema() {}

    /** Call once when the server process starts (idempotent). */
    public static void ensureApprovalQueueTablesAtStartup() throws SQLException {
        ensureCityChangeRequestTable();
        ensureMapChangeRequestTable();
        ensureCityPriceChangeRequestTable();
        ensureCustomerMapUpdateNoticeTable();
    }

    public static void ensureCityChangeRequestTable() throws SQLException {
        try (Connection conn = DB.getConnection(); Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS city_change_request (
                        request_id INT AUTO_INCREMENT PRIMARY KEY,
                        action_type ENUM('ADD_CITY', 'UPDATE_CITY') NOT NULL,
                        city_id INT NULL,
                        new_city_name VARCHAR(255) NOT NULL,
                        latitude DECIMAL(10,7) NULL,
                        longitude DECIMAL(10,7) NULL,
                        requested_by INT NULL,
                        status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
                        reviewed_by INT NULL,
                        reviewed_at DATETIME NULL,
                        created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4""");
        }
    }

    public static void ensureMapChangeRequestTable() throws SQLException {
        try (Connection conn = DB.getConnection(); Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS map_change_request (
                        request_id INT AUTO_INCREMENT PRIMARY KEY,
                        action_type ENUM('ADD_MAP', 'UPDATE_MAP', 'DELETE_MAP') NOT NULL,
                        city_id INT NOT NULL,
                        map_id INT NULL,
                        title VARCHAR(255) NULL,
                        short_description TEXT NULL,
                        map_image_path VARCHAR(512) NULL,
                        requested_by INT NULL,
                        status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
                        reviewed_by INT NULL,
                        reviewed_at DATETIME NULL,
                        created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4""");
        }
    }

    public static void ensureCityPriceChangeRequestTable() throws SQLException {
        try (Connection conn = DB.getConnection(); Statement st = conn.createStatement()) {
            st.execute("""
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
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4""");
        }
    }

    public static void ensureCustomerMapUpdateNoticeTable() throws SQLException {
        try (Connection conn = DB.getConnection(); Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS customer_map_update_notice (
                        notice_id INT AUTO_INCREMENT PRIMARY KEY,
                        customer_id INT NOT NULL,
                        city_id INT NOT NULL,
                        message VARCHAR(512) NOT NULL,
                        created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                        is_read TINYINT(1) NOT NULL DEFAULT 0
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4""");
        }
    }
}
