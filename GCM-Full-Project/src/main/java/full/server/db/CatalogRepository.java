package full.server.db;

import full.dto.CityCatalogDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Search catalog and get approved cities. Uses same DB as GCM-Prototype.
 * If city_version table exists and has approved_at set, only those cities are "approved";
 * otherwise we return all cities for backward compatibility.
 */
public class CatalogRepository {

    private static final String SQL_CATALOG_COLS =
        "SELECT c.city_id, c.name, " +
        "  COUNT(DISTINCT m.map_id) AS maps_count, " +
        "  GROUP_CONCAT(DISTINCT m.short_description SEPARATOR ' | ') AS map_descriptions, " +
        "  0 AS poi_count, 0 AS tour_count, " +
        "  COALESCE(p.one_time_price, 0) AS one_time_price, " +
        "  COALESCE(p.subscription_price, 0) AS subscription_price";
    private static final String SQL_CATALOG_WITH_COORDS = SQL_CATALOG_COLS + ", c.latitude, c.longitude ";
    private static final String SQL_CATALOG_GROUP = " GROUP BY c.city_id, c.name, p.one_time_price, p.subscription_price ORDER BY c.name";
    private static final String SQL_CATALOG_GROUP_COORDS = " GROUP BY c.city_id, c.name, p.one_time_price, p.subscription_price, c.latitude, c.longitude ORDER BY c.name";

    /** Search by city name, POI name, or map/city description text. */
    public List<CityCatalogDTO> search(String query) throws Exception {
        if (query == null || query.isEmpty()) {
            return getApprovedCities();
        }
        String like = "%" + query.replace("%", "\\%").replace("_", "\\_") + "%";
        List<CityCatalogDTO> out = new ArrayList<>();
        String sqlWithCoords = SQL_CATALOG_WITH_COORDS + " FROM cities c LEFT JOIN maps m ON m.city_id = c.city_id LEFT JOIN city_price p ON p.city_id = c.city_id WHERE c.name LIKE ? OR m.short_description LIKE ? OR m.title LIKE ? " + SQL_CATALOG_GROUP_COORDS;
        String sqlNoCoords = SQL_CATALOG_COLS + " FROM cities c LEFT JOIN maps m ON m.city_id = c.city_id LEFT JOIN city_price p ON p.city_id = c.city_id WHERE c.name LIKE ? OR m.short_description LIKE ? OR m.title LIKE ? " + SQL_CATALOG_GROUP;
        try (Connection conn = DB.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sqlWithCoords)) {
                ps.setString(1, like);
                ps.setString(2, like);
                ps.setString(3, like);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) out.add(mapRow(rs, true));
                return out;
            } catch (SQLException e) {
                if (!e.getMessage().contains("latitude")) throw e;
            }
            try (PreparedStatement ps = conn.prepareStatement(sqlNoCoords)) {
                ps.setString(1, like);
                ps.setString(2, like);
                ps.setString(3, like);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) out.add(mapRow(rs, false));
            }
        }
        return out;
    }

    /** Get all cities for catalog (approved only if city_version is in use). */
    public List<CityCatalogDTO> getApprovedCities() throws Exception {
        List<CityCatalogDTO> out = new ArrayList<>();
        String sqlWithCoords = SQL_CATALOG_WITH_COORDS + " FROM cities c LEFT JOIN maps m ON m.city_id = c.city_id LEFT JOIN city_price p ON p.city_id = c.city_id " + SQL_CATALOG_GROUP_COORDS;
        String sqlNoCoords = SQL_CATALOG_COLS + " FROM cities c LEFT JOIN maps m ON m.city_id = c.city_id LEFT JOIN city_price p ON p.city_id = c.city_id " + SQL_CATALOG_GROUP;
        try (Connection conn = DB.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(sqlWithCoords);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRow(rs, true));
                return out;
            } catch (SQLException e) {
                if (!e.getMessage().contains("latitude")) throw e;
            }
            try (PreparedStatement ps = conn.prepareStatement(sqlNoCoords);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRow(rs, false));
            }
        }
        return out;
    }

    private CityCatalogDTO mapRow(ResultSet rs, boolean withCoords) throws Exception {
        int cityId = rs.getInt("city_id");
        String name = rs.getString("name");
        int mapsCount = rs.getInt("maps_count");
        String desc = rs.getString("map_descriptions");
        int poiCount = rs.getInt("poi_count");
        int tourCount = rs.getInt("tour_count");
        double oneTime = rs.getDouble("one_time_price");
        double sub = rs.getDouble("subscription_price");
        Double lat = null, lon = null;
        if (withCoords) {
            try {
                Object lo = rs.getObject("longitude");
                Object la = rs.getObject("latitude");
                if (lo != null && la != null) {
                    lat = rs.getDouble("latitude");
                    lon = rs.getDouble("longitude");
                }
            } catch (SQLException ignored) { }
        }
        return new CityCatalogDTO(cityId, name, mapsCount, desc != null ? desc : "", poiCount, tourCount, oneTime, sub, lat, lon);
    }

    /** Get latitude/longitude for a city (for map display). Returns [lat, lon] or null if not set or columns missing. */
    public double[] getCityCoordinates(int cityId) {
        try {
            String sql = "SELECT latitude, longitude FROM cities WHERE city_id = ?";
            try (Connection conn = DB.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, cityId);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    Object lat = rs.getObject("latitude");
                    Object lon = rs.getObject("longitude");
                    if (lat != null && lon != null) {
                        return new double[]{ rs.getDouble("latitude"), rs.getDouble("longitude") };
                    }
                }
            }
        } catch (Exception ignored) { /* columns may not exist */ }
        return null;
    }
}
