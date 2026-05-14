package full.server.db;

import full.dto.CityPriceChangeRequestDTO;
import full.dto.ProposeCityPricePayload;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Queues catalog price changes from content managers until a manager approves (applies to {@code city_price}).
 */
public class CityPriceChangeRepository {

    private final PurchaseRepository purchaseRepo = new PurchaseRepository();

    private static final String SQL_INSERT =
            "INSERT INTO city_price_change_request (city_id, new_one_time_price, new_subscription_price, requested_by, status) "
                    + "VALUES (?,?,?,?, 'PENDING')";

    private static final String SQL_HAS_PENDING_FOR_CITY =
            "SELECT 1 FROM city_price_change_request WHERE city_id = ? AND status = 'PENDING' LIMIT 1";

    private static final String SQL_LIST_PENDING =
            "SELECT r.request_id, r.city_id, c.name AS city_name, r.new_one_time_price, r.new_subscription_price, "
                    + "COALESCE(r.requested_by, 0) AS req_by, COALESCE(u.email, '') AS req_email, r.created_at "
                    + "FROM city_price_change_request r JOIN cities c ON c.city_id = r.city_id "
                    + "LEFT JOIN user u ON u.user_id = r.requested_by "
                    + "WHERE r.status = 'PENDING' ORDER BY r.created_at DESC";

    private static final String SQL_GET_PENDING_ROW =
            "SELECT city_id, new_one_time_price, new_subscription_price, status "
                    + "FROM city_price_change_request WHERE request_id = ?";

    private static final String SQL_APPROVE_META =
            "UPDATE city_price_change_request SET status = 'APPROVED', reviewed_by = ?, reviewed_at = NOW() "
                    + "WHERE request_id = ? AND status = 'PENDING'";

    private static final String SQL_REJECT_META =
            "UPDATE city_price_change_request SET status = 'REJECTED', reviewed_by = ?, reviewed_at = NOW() "
                    + "WHERE request_id = ? AND status = 'PENDING'";

    private static final String SQL_UPSERT_PRICE =
            "UPDATE city_price SET one_time_price = ?, subscription_price = ? WHERE city_id = ?";

    private static final String SQL_INSERT_PRICE_ROW =
            "INSERT INTO city_price (city_id, one_time_price, subscription_price, subscription_max_months) VALUES (?,?,?,6)";

    public void submit(ProposeCityPricePayload payload) throws Exception {
        ensureSchema();
        Double o = payload.getNewOneTimePrice();
        Double s = payload.getNewSubscriptionPrice();
        boolean changeOt = o != null;
        boolean changeSub = s != null;
        if (!changeOt && !changeSub) {
            throw new IllegalArgumentException("Provide at least one new price (one-time and/or subscription).");
        }
        if (changeOt && o <= 0) {
            throw new IllegalArgumentException("One-time price must be positive.");
        }
        if (changeSub && s <= 0) {
            throw new IllegalArgumentException("Subscription price must be positive.");
        }
        int cityId = payload.getCityId();
        verifyCityExists(cityId);
        try (Connection conn = DB.getConnection()) {
            if (hasPendingForCity(conn, cityId)) {
                throw new IllegalArgumentException(
                        "A price change request is already pending for this city. Wait for manager approval.");
            }
            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
                ps.setInt(1, cityId);
                if (changeOt) {
                    ps.setDouble(2, o);
                } else {
                    ps.setNull(2, java.sql.Types.DOUBLE);
                }
                if (changeSub) {
                    ps.setDouble(3, s);
                } else {
                    ps.setNull(3, java.sql.Types.DOUBLE);
                }
                ps.setInt(4, payload.getSubmittedByUserId());
                ps.executeUpdate();
            }
        }
    }

    private void verifyCityExists(int cityId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM cities WHERE city_id = ?")) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                throw new IllegalArgumentException("City not found.");
            }
        }
    }

    private static boolean hasPendingForCity(Connection conn, int cityId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_HAS_PENDING_FOR_CITY)) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            return rs.next();
        }
    }

    public List<CityPriceChangeRequestDTO> listPending() throws Exception {
        ensureSchema();
        List<CityPriceChangeRequestDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_PENDING);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int cityId = rs.getInt("city_id");
                double otRaw = rs.getDouble("new_one_time_price");
                Double propOt = rs.wasNull() ? null : otRaw;
                double subRaw = rs.getDouble("new_subscription_price");
                Double propSub = rs.wasNull() ? null : subRaw;
                double[] cur = purchaseRepo.getCityPrice(cityId);
                out.add(new CityPriceChangeRequestDTO(
                        rs.getInt("request_id"),
                        cityId,
                        rs.getString("city_name"),
                        cur[0],
                        cur[1],
                        propOt,
                        propSub,
                        rs.getInt("req_by"),
                        rs.getString("req_email"),
                        formatTs(rs.getTimestamp("created_at"))));
            }
        }
        return out;
    }

    /**
     * Apply proposed prices merged with current catalog row; marks request approved.
     *
     * @return affected city id (for purchaser notices)
     */
    public int approveAndApply(int requestId, int managerUserId) throws Exception {
        ensureSchema();
        try (Connection conn = DB.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int cityId;
                Double newOtObj;
                Double newSubObj;
                try (PreparedStatement ps = conn.prepareStatement(SQL_GET_PENDING_ROW)) {
                    ps.setInt(1, requestId);
                    ResultSet rs = ps.executeQuery();
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Price request not found.");
                    }
                    if (!"PENDING".equalsIgnoreCase(rs.getString("status"))) {
                        throw new IllegalStateException("Request is not pending.");
                    }
                    cityId = rs.getInt("city_id");
                    double ox = rs.getDouble("new_one_time_price");
                    newOtObj = rs.wasNull() ? null : ox;
                    double sx = rs.getDouble("new_subscription_price");
                    newSubObj = rs.wasNull() ? null : sx;
                }

                double[] cur = fetchPriceConn(conn, cityId);
                double mergedOt = newOtObj != null ? newOtObj : cur[0];
                double mergedSub = newSubObj != null ? newSubObj : cur[1];

                try (PreparedStatement ps = conn.prepareStatement(SQL_UPSERT_PRICE)) {
                    ps.setDouble(1, mergedOt);
                    ps.setDouble(2, mergedSub);
                    ps.setInt(3, cityId);
                    int n = ps.executeUpdate();
                    if (n == 0) {
                        try (PreparedStatement ins = conn.prepareStatement(SQL_INSERT_PRICE_ROW)) {
                            ins.setInt(1, cityId);
                            ins.setDouble(2, mergedOt);
                            ins.setDouble(3, mergedSub);
                            ins.executeUpdate();
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(SQL_APPROVE_META)) {
                    ps.setInt(1, managerUserId);
                    ps.setInt(2, requestId);
                    if (ps.executeUpdate() != 1) {
                        throw new IllegalStateException("Approve update failed.");
                    }
                }

                conn.commit();
                return cityId;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private static double[] fetchPriceConn(Connection conn, int cityId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT one_time_price, COALESCE(subscription_price, 0) AS subscription_price FROM city_price WHERE city_id = ?")) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new double[]{rs.getDouble("one_time_price"), rs.getDouble("subscription_price")};
            }
        }
        return new double[]{0, 0};
    }

    public void reject(int requestId, int reviewerUserId) throws Exception {
        ensureSchema();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_REJECT_META)) {
            ps.setInt(1, reviewerUserId);
            ps.setInt(2, requestId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("Request not pending or not found.");
            }
        }
    }

    private static String formatTs(Timestamp t) {
        return t != null ? t.toString() : "";
    }

    private static void ensureSchema() throws SQLException {
        ApprovalQueueSchema.ensureCityPriceChangeRequestTable();
    }
}
