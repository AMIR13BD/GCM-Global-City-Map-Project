package full.server.db;

import full.dto.PoiDTO;
import full.dto.SavePoiPayload;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** POIs belonging to a map/site (restaurants, viewpoints, etc.). */
public class PoiRepository {

    private static final String SQL_LIST_BY_MAP =
            "SELECT poi_id, map_id, name, location_x, location_y, category, description, `accessible` "
                    + "FROM poi WHERE map_id = ? ORDER BY category, name";
    private static final String SQL_INSERT =
            "INSERT INTO poi (map_id, name, location_x, location_y, category, description, `accessible`) VALUES (?,?,?,?,?,?,?)";
    private static final String SQL_UPDATE =
            "UPDATE poi SET name=?, location_x=?, location_y=?, category=?, description=?, `accessible`=? WHERE poi_id=? AND map_id=?";
    private static final String SQL_DELETE = "DELETE FROM poi WHERE poi_id=?";

    public List<PoiDTO> listByMapId(int mapId) throws Exception {
        List<PoiDTO> out = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_MAP)) {
            ps.setInt(1, mapId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new PoiDTO(
                        rs.getInt("poi_id"),
                        rs.getInt("map_id"),
                        rs.getString("name"),
                        rs.getDouble("location_x"),
                        rs.getDouble("location_y"),
                        rs.getString("category"),
                        rs.getString("description"),
                        rs.getInt("accessible") != 0));
            }
        }
        return out;
    }

    /** Insert or update. Returns new poi_id for insert, or existing id for update. */
    public int save(SavePoiPayload p) throws Exception {
        if (p.getMapId() <= 0) throw new IllegalArgumentException("Map id required");
        if (p.getName().isEmpty()) throw new IllegalArgumentException("Place name required");
        try (Connection conn = DB.getConnection()) {
            if (p.getPoiId() <= 0) {
                try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT, PreparedStatement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, p.getMapId());
                    ps.setString(2, p.getName());
                    ps.setDouble(3, p.getLocationX());
                    ps.setDouble(4, p.getLocationY());
                    ps.setString(5, p.getCategory().isEmpty() ? "Place" : p.getCategory());
                    ps.setString(6, p.getDescription());
                    ps.setInt(7, p.isAccessible() ? 1 : 0);
                    ps.executeUpdate();
                    ResultSet keys = ps.getGeneratedKeys();
                    if (keys.next()) return keys.getInt(1);
                }
                throw new IllegalStateException("Insert POI failed");
            }
            try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
                ps.setString(1, p.getName());
                ps.setDouble(2, p.getLocationX());
                ps.setDouble(3, p.getLocationY());
                ps.setString(4, p.getCategory().isEmpty() ? "Place" : p.getCategory());
                ps.setString(5, p.getDescription());
                ps.setInt(6, p.isAccessible() ? 1 : 0);
                ps.setInt(7, p.getPoiId());
                ps.setInt(8, p.getMapId());
                if (ps.executeUpdate() != 1) throw new IllegalArgumentException("POI not found or wrong map");
                return p.getPoiId();
            }
        }
    }

    public boolean delete(int poiId) throws Exception {
        if (poiId <= 0) return false;
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, poiId);
            return ps.executeUpdate() == 1;
        }
    }
}
