package full.server.db;

import full.dto.AddMapPayload;
import full.dto.MapChangeRequestDTO;
import full.dto.SubmitMapDeletePayload;

import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Queues map add/update/delete until a content manager approves.
 */
public class MapChangeRepository {

    private final CityMapRepository cityMapRepo = new CityMapRepository();

    private static final String SQL_INSERT =
            "INSERT INTO map_change_request (action_type, city_id, map_id, title, short_description, map_image_path, requested_by, status) "
                    + "VALUES (?,?,?,?,?,?,?,'PENDING')";

    private static final String SQL_LIST_PENDING =
            "SELECT r.request_id, r.action_type, r.city_id, c.name AS city_name, r.map_id, r.title, r.short_description, COALESCE(r.map_image_path,'') AS map_image_path, "
                    + "COALESCE(r.requested_by, 0) AS req_by, COALESCE(u.email,'') AS req_email, r.status, r.created_at "
                    + "FROM map_change_request r "
                    + "JOIN cities c ON c.city_id = r.city_id "
                    + "LEFT JOIN user u ON u.user_id = r.requested_by "
                    + "WHERE r.status = 'PENDING' AND (? IS NULL OR r.city_id = ?) ORDER BY r.created_at DESC";

    private static final String SQL_GET_ONE =
            "SELECT r.action_type, r.city_id, c.name AS city_name, r.map_id, r.title, r.short_description, COALESCE(r.map_image_path,'') AS map_image_path, r.requested_by, r.status "
                    + "FROM map_change_request r JOIN cities c ON c.city_id = r.city_id "
                    + "WHERE r.request_id = ? FOR UPDATE";

    private static final String SQL_APPROVE_META =
            "UPDATE map_change_request SET status='APPROVED', reviewed_by=?, reviewed_at=NOW() WHERE request_id=? AND status='PENDING'";

    private static final String SQL_REJECT_META =
            "UPDATE map_change_request SET status='REJECTED', reviewed_by=?, reviewed_at=NOW() WHERE request_id=? AND status='PENDING'";

    public void submitAdd(AddMapPayload payload) throws Exception {
        ensureMapSchema();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setString(1, "ADD_MAP");
            ps.setInt(2, payload.getCityId());
            ps.setNull(3, java.sql.Types.INTEGER);
            ps.setString(4, payload.getTitle());
            ps.setString(5, payload.getShortDescription() != null ? payload.getShortDescription() : "");
            ps.setString(6, payload.getMapImagePath());
            ps.setInt(7, payload.getSubmittedByUserId());
            ps.executeUpdate();
        }
    }

    public void submitUpdateImage(int mapId, String newImagePath, int requestedByUserId) throws Exception {
        ensureMapSchema();
        try (Connection conn = DB.getConnection()) {
            Integer cityId;
            String title;
            String sd;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT city_id, title, COALESCE(short_description,'') FROM maps WHERE map_id = ?")) {
                ps.setInt(1, mapId);
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) throw new IllegalArgumentException("Map not found");
                cityId = rs.getInt(1);
                title = rs.getString(2);
                sd = rs.getString(3);
            }
            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
                ps.setString(1, "UPDATE_MAP");
                ps.setInt(2, cityId);
                ps.setInt(3, mapId);
                ps.setString(4, title);
                ps.setString(5, sd);
                ps.setString(6, newImagePath != null ? newImagePath : "");
                ps.setInt(7, requestedByUserId);
                ps.executeUpdate();
            }
        }
    }

    public void submitDelete(SubmitMapDeletePayload payload) throws Exception {
        ensureMapSchema();
        try (Connection conn = DB.getConnection()) {
            int mapId = payload.getMapId();
            Integer cityId;
            String title;
            String sd;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT city_id, title, COALESCE(short_description,'') FROM maps WHERE map_id = ?")) {
                ps.setInt(1, mapId);
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) throw new IllegalArgumentException("Map not found");
                cityId = rs.getInt(1);
                title = rs.getString(2);
                sd = rs.getString(3);
            }
            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
                ps.setString(1, "DELETE_MAP");
                ps.setInt(2, cityId);
                ps.setInt(3, mapId);
                ps.setString(4, title);
                ps.setString(5, sd);
                ps.setString(6, "");
                ps.setInt(7, payload.getSubmittedByUserId());
                ps.executeUpdate();
            }
        }
    }

    public List<MapChangeRequestDTO> listPending(Integer cityFilter) throws Exception {
        ensureMapSchema();
        List<MapChangeRequestDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_PENDING)) {
            if (cityFilter == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, cityFilter);
                ps.setInt(2, cityFilter);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int mid = rs.getInt("map_id");
                boolean wasNull = rs.wasNull();
                out.add(new MapChangeRequestDTO(
                        rs.getInt("request_id"),
                        rs.getString("action_type"),
                        rs.getInt("city_id"),
                        rs.getString("city_name"),
                        wasNull ? null : mid,
                        rs.getString("title"),
                        rs.getString("short_description"),
                        rs.getString("map_image_path"),
                        rs.getInt("req_by"),
                        rs.getString("req_email"),
                        rs.getString("status"),
                        formatTs(rs.getTimestamp("created_at"))));
            }
        }
        return out;
    }

    private static String formatTs(Timestamp t) {
        return t != null ? t.toString() : "";
    }

    /**
     * Apply change, mark approved, return city_id for notifications.
     */
    public int approveAndApply(int requestId, int reviewerUserId, CustomerNoticeRepository notices) throws Exception {
        ensureMapSchema();
        try (Connection conn = DB.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String action;
                int cityId;
                String cityName;
                int mapIdCol;
                boolean mapIdWasNull;
                String title;
                String sd;
                String img;
                try (PreparedStatement ps = conn.prepareStatement(SQL_GET_ONE)) {
                    ps.setInt(1, requestId);
                    ResultSet rs = ps.executeQuery();
                    if (!rs.next()) throw new IllegalArgumentException("Request not found");
                    if (!"PENDING".equalsIgnoreCase(rs.getString("status"))) {
                        throw new IllegalStateException("Request is not pending");
                    }
                    action = rs.getString("action_type");
                    cityId = rs.getInt("city_id");
                    cityName = rs.getString("city_name");
                    mapIdCol = rs.getInt("map_id");
                    mapIdWasNull = rs.wasNull();
                    title = rs.getString("title");
                    sd = rs.getString("short_description");
                    img = rs.getString("map_image_path");
                }

                try (PreparedStatement pu = conn.prepareStatement(SQL_APPROVE_META)) {
                    pu.setInt(1, reviewerUserId);
                    pu.setInt(2, requestId);
                    pu.executeUpdate();
                }

                String notifyMsg;
                if ("ADD_MAP".equals(action)) {
                    cityMapRepo.addMap(conn, cityId, title, sd, img != null && !img.isEmpty() ? img : null);
                    notifyMsg = "A new map/site was approved and published for " + cityName + ": " + title;
                } else if ("UPDATE_MAP".equals(action)) {
                    if (mapIdWasNull) throw new IllegalStateException("Invalid update request");
                    cityMapRepo.updateMapImage(conn, mapIdCol, img != null && !img.isEmpty() ? img : null);
                    notifyMsg = "An approved update was published for \"" + title + "\" in " + cityName + " (map image).";
                } else if ("DELETE_MAP".equals(action)) {
                    if (mapIdWasNull) throw new IllegalStateException("Invalid delete request");
                    cityMapRepo.deleteMap(conn, mapIdCol);
                    notifyMsg = "An approved removal was applied in " + cityName + ": \"" + title + "\" is no longer in the catalog.";
                } else {
                    throw new IllegalStateException("Unknown action " + action);
                }

                conn.commit();

                notices.notifyPurchasersOfCityChange(cityId, notifyMsg);
                return cityId;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void reject(int requestId, int reviewerUserId) throws Exception {
        ensureMapSchema();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_REJECT_META)) {
            ps.setInt(1, reviewerUserId);
            ps.setInt(2, requestId);
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Request not pending or not found");
        }
    }

    private static void ensureMapSchema() throws SQLException {
        ApprovalQueueSchema.ensureMapChangeRequestTable();
    }
}
