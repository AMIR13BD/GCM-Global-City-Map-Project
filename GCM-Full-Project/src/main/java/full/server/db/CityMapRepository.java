package full.server.db;

import full.dto.MapSearchHitDTO;
import full.dto.MapWithImageDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** Add city, add map (with optional image path), get maps with image path. */
public class CityMapRepository {

    /** City + site labels for customer map-update notices. */
    public record MapSiteContext(int cityId, String cityName, String mapTitle) {}

    private static final String SQL_INSERT_CITY = "INSERT INTO cities (name) VALUES (?)";
    private static final String SQL_INSERT_PRICE = "INSERT INTO city_price (city_id, one_time_price, subscription_price, subscription_max_months) VALUES (?, 0, 0, 6)";
    private static final String SQL_INSERT_MAP = "INSERT INTO maps (city_id, title, short_description, map_image_path) VALUES (?, ?, ?, ?)";
    private static final String SQL_DELETE_MAP = "DELETE FROM maps WHERE map_id = ?";
    private static final String SQL_UPDATE_IMAGE = "UPDATE maps SET map_image_path = ? WHERE map_id = ?";
    private static final String SQL_GET_MAPS_WITH_IMAGE =
        "SELECT map_id, title, short_description, COALESCE(map_image_path, '') AS map_image_path FROM maps WHERE city_id = ? ORDER BY title";
    private static final String SQL_SEARCH_MAP_SITES =
        "SELECT m.map_id, m.city_id, c.name AS city_name, m.title, m.short_description, "
            + "COALESCE(m.map_image_path, '') AS map_image_path "
            + "FROM maps m JOIN cities c ON c.city_id = m.city_id "
            + "WHERE m.title LIKE ? OR m.short_description LIKE ? "
            + "ORDER BY c.name, m.title";

    public int addCity(String name) throws Exception {
        return addCity(name, null, null);
    }

    public int addCity(String name, Double latitude, Double longitude) throws Exception {
        try (Connection conn = DB.getConnection()) {
            return addCity(conn, name, latitude, longitude);
        }
    }

    /** Insert city plus default price row; optional coordinates if columns exist. */
    public int addCity(Connection conn, String name, Double latitude, Double longitude) throws Exception {
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("City name required");
        String n = name.trim();
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_CITY, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, n);
            ps.executeUpdate();
            ResultSet rs = ps.getGeneratedKeys();
            if (!rs.next()) throw new IllegalStateException("Insert city failed");
            int cityId = rs.getInt(1);
            try (PreparedStatement ps2 = conn.prepareStatement(SQL_INSERT_PRICE)) {
                ps2.setInt(1, cityId);
                ps2.executeUpdate();
            }
            applyCityCoordinates(conn, cityId, latitude, longitude);
            return cityId;
        }
    }

    private void applyCityCoordinates(Connection conn, int cityId, Double latitude, Double longitude) throws Exception {
        if (latitude == null || longitude == null) return;
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE cities SET latitude = ?, longitude = ? WHERE city_id = ?")) {
            ps.setDouble(1, latitude);
            ps.setDouble(2, longitude);
            ps.setInt(3, cityId);
            ps.executeUpdate();
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            if (msg.contains("latitude") || msg.contains("longitude") || msg.contains("unknown column")) {
                return;
            }
            throw e;
        }
    }

    /**
     * Update display name (non-blank only) and/or coordinates (both coordinates required to change geo).
     */
    public void updateCityDetails(Connection conn, int cityId, String proposedName,
                                  Double latitude, Double longitude) throws Exception {
        if (proposedName != null && !proposedName.trim().isEmpty()) {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE cities SET name = ? WHERE city_id = ?")) {
                ps.setString(1, proposedName.trim());
                ps.setInt(2, cityId);
                if (ps.executeUpdate() != 1) throw new IllegalArgumentException("City not found");
            }
        }
        applyCityCoordinates(conn, cityId, latitude, longitude);
    }

    public void updateCityDetails(int cityId, String proposedName, Double latitude, Double longitude) throws Exception {
        try (Connection conn = DB.getConnection()) {
            updateCityDetails(conn, cityId, proposedName, latitude, longitude);
        }
    }

    public int addMap(int cityId, String title, String shortDescription, String mapImagePath) throws Exception {
        try (Connection conn = DB.getConnection()) {
            return addMap(conn, cityId, title, shortDescription, mapImagePath);
        }
    }

    /** Same as {@link #addMap(int, String, String, String)} using an existing connection (for transactions). */
    public int addMap(Connection conn, int cityId, String title, String shortDescription, String mapImagePath) throws Exception {
        if (title == null || title.trim().isEmpty()) throw new IllegalArgumentException("Map title required");
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_MAP, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, cityId);
            ps.setString(2, title.trim());
            ps.setString(3, shortDescription != null ? shortDescription : "");
            ps.setString(4, mapImagePath != null && !mapImagePath.isEmpty() ? mapImagePath : null);
            ps.executeUpdate();
            ResultSet rs = ps.getGeneratedKeys();
            if (rs.next()) return rs.getInt(1);
        }
        throw new IllegalStateException("Insert map failed");
    }

    /** Maps/sites whose title or description matches the query (for catalog section search). */
    public List<MapSearchHitDTO> searchMapSites(String query) throws Exception {
        List<MapSearchHitDTO> out = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return out;
        String like = "%" + query.replace("%", "\\%").replace("_", "\\_") + "%";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SEARCH_MAP_SITES)) {
            ps.setString(1, like);
            ps.setString(2, like);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new MapSearchHitDTO(
                    rs.getInt("map_id"),
                    rs.getInt("city_id"),
                    rs.getString("city_name"),
                    rs.getString("title"),
                    rs.getString("short_description"),
                    rs.getString("map_image_path")));
            }
        }
        return out;
    }

    public List<MapWithImageDTO> getMapsWithImage(int cityId) throws Exception {
        List<MapWithImageDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_GET_MAPS_WITH_IMAGE)) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new MapWithImageDTO(
                    rs.getInt("map_id"),
                    rs.getString("title"),
                    rs.getString("short_description"),
                    rs.getString("map_image_path")
                ));
            }
        }
        return out;
    }

    public boolean deleteMap(int mapId) throws Exception {
        try (Connection conn = DB.getConnection()) {
            return deleteMap(conn, mapId);
        }
    }

    public boolean deleteMap(Connection conn, int mapId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(SQL_DELETE_MAP)) {
            ps.setInt(1, mapId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateMapImage(int mapId, String imagePath) throws Exception {
        try (Connection conn = DB.getConnection()) {
            return updateMapImage(conn, mapId, imagePath);
        }
    }

    public boolean updateMapImage(Connection conn, int mapId, String imagePath) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_IMAGE)) {
            ps.setString(1, imagePath != null && !imagePath.isEmpty() ? imagePath : null);
            ps.setInt(2, mapId);
            return ps.executeUpdate() == 1;
        }
    }

    /** For notices: resolve city and labels before a map row may be deleted. */
    public MapSiteContext getMapSiteContext(int mapId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT m.city_id, c.name AS city_name, m.title FROM maps m "
                             + "JOIN cities c ON c.city_id = m.city_id WHERE m.map_id = ?")) {
            ps.setInt(1, mapId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            return new MapSiteContext(rs.getInt("city_id"), rs.getString("city_name"), rs.getString("title"));
        }
    }

    public String getCityName(int cityId) throws Exception {
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT name FROM cities WHERE city_id = ?")) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            return rs.getString(1);
        }
    }
}
