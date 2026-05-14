package full.server.db;

import full.dto.EmployeeLoginDTO;
import full.dto.StaffUserDTO;
import full.server.StaffRole;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Internal staff accounts (user table) with roles. */
public class UserRepository {

    private static final String SQL_INSERT =
            "INSERT INTO `user` (email, password, role) VALUES (?, ?, 'EMPLOYEE')";
    private static final String SQL_INSERT_LEGACY = "INSERT INTO `user` (email, password) VALUES (?, ?)";

    private static final String SQL_LOGIN_ROLE =
            "SELECT user_id, email, COALESCE(role, 'EMPLOYEE') AS role FROM `user` WHERE email = ? AND password = ? LIMIT 1";

    private static final String SQL_LOGIN_LEGACY =
            "SELECT user_id, email FROM `user` WHERE email = ? AND password = ? LIMIT 1";

    private static final String SQL_ROLE_BY_ID = "SELECT COALESCE(role, 'EMPLOYEE') FROM `user` WHERE user_id = ?";

    private static final String SQL_EMAIL_BY_ID = "SELECT email FROM `user` WHERE user_id = ? LIMIT 1";

    /**
     * Seeded supervisor from sample_data. If migration never set {@code role=MANAGER}, we still grant
     * manager powers and persist MANAGER on first login when DB role is still EMPLOYEE.
     */
    public static final String SEED_PRIMARY_MANAGER_EMAIL = "manager@gcm.com";

    private static final String SQL_LIST_STAFF =
            "SELECT user_id, email, COALESCE(role, 'EMPLOYEE') AS role FROM `user` ORDER BY email";

    private static final String SQL_LIST_STAFF_NO_ROLE_COLUMN =
            "SELECT user_id, email FROM `user` ORDER BY email";

    private static final String SQL_UPDATE_ROLE =
            "UPDATE `user` SET role = ? WHERE user_id = ?";

    public boolean addUser(String email, String password) throws Exception {
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Email and password required");
        }
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setString(1, email.trim());
            ps.setString(2, password);
            return ps.executeUpdate() == 1;
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Unknown column")) {
                try (Connection conn = DB.getConnection();
                     PreparedStatement ps = conn.prepareStatement(SQL_INSERT_LEGACY)) {
                    ps.setString(1, email.trim());
                    ps.setString(2, password);
                    return ps.executeUpdate() == 1;
                }
            }
            throw e;
        }
    }

    public EmployeeLoginDTO loginEmployee(String email, String password) throws Exception {
        if (email == null || password == null || email.isEmpty() || password.isEmpty()) {
            return null;
        }
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LOGIN_ROLE)) {
            ps.setString(1, email.trim());
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            int id = rs.getInt("user_id");
            String em = rs.getString("email");
            String stored = rs.getString("role");
            return finishLoginDto(id, em, stored);
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Unknown column")) {
                return loginEmployeeLegacy(email.trim(), password);
            }
            throw e;
        }
    }

    private EmployeeLoginDTO loginEmployeeLegacy(String email, String password) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LOGIN_LEGACY)) {
            ps.setString(1, email);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            int id = rs.getInt("user_id");
            String em = rs.getString("email");
            return finishLoginDto(id, em, "EMPLOYEE");
        }
    }

    private EmployeeLoginDTO finishLoginDto(int userId, String email, String storedRoleFromDb) {
        StaffRole effective = effectiveRoleFromRow(email, storedRoleFromDb);
        if (effective == StaffRole.MANAGER
                && StaffRole.parseDb(storedRoleFromDb) == StaffRole.EMPLOYEE
                && isSeedPrimaryManagerEmail(email)) {
            try {
                setUserRole(userId, StaffRole.MANAGER);
            } catch (Exception ignored) {
                // e.g. old DB without role column — session still behaves as MANAGER
            }
        }
        return new EmployeeLoginDTO(userId, email, effective.name());
    }

    /**
     * When DB row is still default EMPLOYEE, treat seeded admin {@link #SEED_PRIMARY_MANAGER_EMAIL}
     * as MANAGER so UI/RBAC matches sample_data expectations.
     */
    public static StaffRole effectiveRoleFromRow(String email, String storedRoleFromDb) {
        StaffRole stored = StaffRole.parseDb(storedRoleFromDb);
        if (stored != StaffRole.EMPLOYEE) {
            return stored;
        }
        if (isSeedPrimaryManagerEmail(email)) {
            return StaffRole.MANAGER;
        }
        return StaffRole.EMPLOYEE;
    }

    private static boolean isSeedPrimaryManagerEmail(String email) {
        return email != null && SEED_PRIMARY_MANAGER_EMAIL.equalsIgnoreCase(email.trim());
    }

    public String getEmail(int userId) throws Exception {
        if (userId <= 0) {
            return "";
        }
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_EMAIL_BY_ID)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            return rs.next() && rs.getString(1) != null ? rs.getString(1) : "";
        }
    }

    /**
     * Effective role for RBAC — includes bootstrap for {@link #SEED_PRIMARY_MANAGER_EMAIL} when DB role
     * lagged behind.
     */
    public StaffRole effectiveRole(int userId) throws Exception {
        if (userId <= 0) {
            return StaffRole.EMPLOYEE;
        }
        return effectiveRoleFromRow(getEmail(userId), getRoleString(userId));
    }

    public String getRoleString(int userId) throws Exception {
        if (userId <= 0) {
            return "EMPLOYEE";
        }
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_ROLE_BY_ID)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return "EMPLOYEE";
            }
            return rs.getString(1);
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Unknown column")) {
                return "EMPLOYEE";
            }
            throw e;
        }
    }

    /** @deprecated use {@link #effectiveRole(int)} */
    @Deprecated
    public StaffRole roleOf(int userId) throws Exception {
        return effectiveRole(userId);
    }

    /** Manager or content manager may approve employee map submissions. */
    public boolean canApproveMapChanges(int userId) throws Exception {
        return effectiveRole(userId).canApproveMaps();
    }

    /** @deprecated use {@link #canApproveMapChanges(int)} */
    @Deprecated
    public boolean isContentManager(int userId) throws Exception {
        return canApproveMapChanges(userId);
    }

    public List<StaffUserDTO> listStaffUsers() throws Exception {
        List<StaffUserDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_STAFF);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String em = rs.getString("email");
                String stored = rs.getString("role");
                out.add(new StaffUserDTO(
                        rs.getInt("user_id"),
                        em,
                        effectiveRoleFromRow(em, stored).name()));
            }
            return out;
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Unknown column")) {
                return listStaffUsersWithoutRoleColumn();
            }
            throw e;
        }
    }

    private List<StaffUserDTO> listStaffUsersWithoutRoleColumn() throws Exception {
        List<StaffUserDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_STAFF_NO_ROLE_COLUMN);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String em = rs.getString("email");
                out.add(new StaffUserDTO(
                        rs.getInt("user_id"),
                        em,
                        effectiveRoleFromRow(em, "EMPLOYEE").name()));
            }
        }
        return out;
    }

    public void setUserRole(int targetUserId, StaffRole newRole) throws Exception {
        if (targetUserId <= 0 || newRole == null) {
            throw new IllegalArgumentException("Invalid user or role");
        }
        ensureUserRoleColumnExists();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_ROLE)) {
            ps.setString(1, newRole.name());
            ps.setInt(2, targetUserId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("User not found");
            }
        }
    }

    /**
     * Databases created before roles were added have no {@code user.role}; add it automatically
     * (matches {@code employee_roles_map_approval.sql}). Safe if the column already exists.
     */
    private static void ensureUserRoleColumnExists() throws SQLException {
        try (Connection conn = DB.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate("ALTER TABLE `user` ADD COLUMN role VARCHAR(40) NOT NULL DEFAULT 'EMPLOYEE'");
        } catch (SQLException e) {
            if (e.getErrorCode() == 1060) {
                return;
            }
            String m = e.getMessage();
            if (m != null && m.toLowerCase().contains("duplicate") && m.toLowerCase().contains("role")) {
                return;
            }
            throw e;
        }
    }
}
