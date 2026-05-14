package full.server.db;

import full.dto.AddCityPayload;
import full.dto.CityChangeRequestDTO;
import full.dto.UpdateCityPayload;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Queues new cities and city metadata edits until a manager or content manager approves.
 */
public class CityChangeRepository {

    private final CityMapRepository cityMapRepo = new CityMapRepository();

    private static final String SQL_INSERT =
            "INSERT INTO city_change_request (action_type, city_id, new_city_name, latitude, longitude, requested_by, status) "
                    + "VALUES (?,?,?,?,?,?, 'PENDING')";

    private static final String SQL_LIST_PENDING =
            "SELECT r.request_id, r.action_type, r.city_id, COALESCE(c.name,'') AS previous_name, "
                    + "r.new_city_name, r.latitude, r.longitude, COALESCE(r.requested_by,0) AS req_by, COALESCE(u.email,'') AS req_email, "
                    + "r.created_at "
                    + "FROM city_change_request r "
                    + "LEFT JOIN cities c ON c.city_id = r.city_id "
                    + "LEFT JOIN user u ON u.user_id = r.requested_by "
                    + "WHERE r.status = 'PENDING' ORDER BY r.created_at DESC";

    private static final String SQL_GET_ONE =
            "SELECT r.action_type, r.city_id, COALESCE(c.name,'') AS previous_name, r.new_city_name, r.latitude, r.longitude, r.status "
                    + "FROM city_change_request r LEFT JOIN cities c ON c.city_id = r.city_id "
                    + "WHERE r.request_id = ? FOR UPDATE";

    private static final String SQL_APPROVE_META =
            "UPDATE city_change_request SET status='APPROVED', reviewed_by=?, reviewed_at=NOW() WHERE request_id=? AND status='PENDING'";

    private static final String SQL_REJECT_META =
            "UPDATE city_change_request SET status='REJECTED', reviewed_by=?, reviewed_at=NOW() WHERE request_id=? AND status='PENDING'";

    public void submitAdd(AddCityPayload payload) throws Exception {
        ensureCitySchema();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            ps.setString(1, "ADD_CITY");
            ps.setNull(2, java.sql.Types.INTEGER);
            ps.setString(3, payload.getCityName());
            Double lat = payload.getLatitude();
            Double lon = payload.getLongitude();
            if (lat != null && lon != null) {
                ps.setDouble(4, lat);
                ps.setDouble(5, lon);
            } else {
                ps.setNull(4, java.sql.Types.DOUBLE);
                ps.setNull(5, java.sql.Types.DOUBLE);
            }
            ps.setInt(6, payload.getSubmittedByUserId());
            ps.executeUpdate();
        }
    }

    public void submitUpdate(UpdateCityPayload payload) throws Exception {
        ensureCitySchema();
        try (Connection conn = DB.getConnection()) {
            String currentName;
            double curLat = Double.NaN;
            double curLon = Double.NaN;
            boolean hasCoords = false;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT name, latitude, longitude FROM cities WHERE city_id = ?")) {
                ps.setInt(1, payload.getCityId());
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) {
                    throw new IllegalArgumentException("City not found");
                }
                currentName = rs.getString(1);
                Object lo = rs.getObject(2);
                Object laObj = rs.getObject(3);
                if (lo != null && laObj != null) {
                    curLat = rs.getDouble(2);
                    curLon = rs.getDouble(3);
                    hasCoords = true;
                }
            }
            String proposed = payload.getNewName() != null ? payload.getNewName().trim() : "";
            if (proposed.isEmpty()) {
                throw new IllegalArgumentException("City name is required");
            }
            boolean nameChanges = currentName == null || !currentName.trim().equals(proposed);
            Double plat = payload.getLatitude();
            Double plon = payload.getLongitude();
            boolean coordProposal = plat != null && plon != null;
            boolean coordChanges = coordProposal && (!hasCoords
                    || Math.abs(curLat - plat) > 1e-7 || Math.abs(curLon - plon) > 1e-7);
            if (!nameChanges && !coordChanges) {
                throw new IllegalArgumentException("No changes submitted");
            }
            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
                ps.setString(1, "UPDATE_CITY");
                ps.setInt(2, payload.getCityId());
                ps.setString(3, proposed);
                if (coordProposal) {
                    ps.setDouble(4, plat);
                    ps.setDouble(5, plon);
                } else {
                    ps.setNull(4, java.sql.Types.DOUBLE);
                    ps.setNull(5, java.sql.Types.DOUBLE);
                }
                ps.setInt(6, payload.getSubmittedByUserId());
                ps.executeUpdate();
            }
        }
    }

    public List<CityChangeRequestDTO> listPending() throws Exception {
        ensureCitySchema();
        List<CityChangeRequestDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_PENDING);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int cid = rs.getInt("city_id");
                boolean cidWasNull = rs.wasNull();
                Double lat = rs.getObject("latitude") != null ? rs.getDouble("latitude") : null;
                Double lon = rs.getObject("longitude") != null ? rs.getDouble("longitude") : null;
                out.add(new CityChangeRequestDTO(
                        rs.getInt("request_id"),
                        rs.getString("action_type"),
                        cidWasNull ? null : cid,
                        rs.getString("previous_name"),
                        rs.getString("new_city_name"),
                        lat,
                        lon,
                        rs.getInt("req_by"),
                        rs.getString("req_email"),
                        formatTs(rs.getTimestamp("created_at"))));
            }
        }
        return out;
    }

    private static String formatTs(Timestamp t) {
        return t != null ? t.toString() : "";
    }

    public int approveAndApply(int requestId, int reviewerUserId, CustomerNoticeRepository notices) throws Exception {
        ensureCitySchema();
        try (Connection conn = DB.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String action;
                Integer existingCityId;
                String proposedName;
                Double lat;
                Double lon;
                try (PreparedStatement ps = conn.prepareStatement(SQL_GET_ONE)) {
                    ps.setInt(1, requestId);
                    ResultSet rs = ps.executeQuery();
                    if (!rs.next()) throw new IllegalArgumentException("Request not found");
                    if (!"PENDING".equalsIgnoreCase(rs.getString("status"))) {
                        throw new IllegalStateException("Request is not pending");
                    }
                    action = rs.getString("action_type");
                    int cidRaw = rs.getInt("city_id");
                    existingCityId = rs.wasNull() ? null : cidRaw;
                    proposedName = rs.getString("new_city_name");
                    lat = rs.getObject("latitude") != null ? rs.getDouble("latitude") : null;
                    lon = rs.getObject("longitude") != null ? rs.getDouble("longitude") : null;
                }
                try (PreparedStatement pu = conn.prepareStatement(SQL_APPROVE_META)) {
                    pu.setInt(1, reviewerUserId);
                    pu.setInt(2, requestId);
                    pu.executeUpdate();
                }
                int notifyCityId;
                String notifyMsg;
                if ("ADD_CITY".equals(action)) {
                    if (proposedName == null || proposedName.trim().isEmpty()) {
                        throw new IllegalStateException("Invalid city name in request");
                    }
                    notifyCityId = cityMapRepo.addCity(conn, proposedName.trim(), lat, lon);
                    notifyMsg = "A new city was added to the catalog: " + proposedName.trim();
                } else if ("UPDATE_CITY".equals(action)) {
                    if (existingCityId == null) throw new IllegalStateException("Invalid update request");
                    cityMapRepo.updateCityDetails(conn, existingCityId, proposedName,
                            lat, lon);
                    notifyCityId = existingCityId;
                    notifyMsg = "City information was updated for \"" + proposedName.trim() + "\".";
                } else {
                    throw new IllegalStateException("Unknown action " + action);
                }
                conn.commit();
                notices.notifyPurchasersOfCityChange(notifyCityId, notifyMsg);
                return notifyCityId;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void reject(int requestId, int reviewerUserId) throws Exception {
        ensureCitySchema();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_REJECT_META)) {
            ps.setInt(1, reviewerUserId);
            ps.setInt(2, requestId);
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Request not pending or not found");
        }
    }

    private static void ensureCitySchema() throws SQLException {
        ApprovalQueueSchema.ensureCityChangeRequestTable();
    }
}
