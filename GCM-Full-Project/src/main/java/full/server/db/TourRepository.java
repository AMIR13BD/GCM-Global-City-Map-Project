package full.server.db;

import full.dto.RecommendedTourDTO;
import full.dto.SaveTourPayload;
import full.dto.TourStopDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** City tours built from POI stops (recommended route). */
public class TourRepository {

    private static final String SQL_FIRST_TOUR =
            "SELECT tour_id, city_id, COALESCE(description, '') AS descr FROM tour WHERE city_id = ? ORDER BY tour_id ASC LIMIT 1";

    private static final String SQL_STOPS =
            "SELECT ts.order_idx, ts.recommended_minutes, p.name AS place_name, m.title AS site_name, COALESCE(p.category, '') AS category "
                    + "FROM tour_stop ts "
                    + "JOIN poi p ON p.poi_id = ts.poi_id "
                    + "JOIN maps m ON m.map_id = p.map_id "
                    + "WHERE ts.tour_id = ? "
                    + "ORDER BY ts.order_idx";

    /** Recommended tour for catalog: smallest tour_id for that city, with ordered stops; null if none. */
    public RecommendedTourDTO getRecommendedTourForCity(int cityId) throws Exception {
        if (cityId <= 0) return null;
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIRST_TOUR)) {
            ps.setInt(1, cityId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return null;
            int tourId = rs.getInt("tour_id");
            int cid = rs.getInt("city_id");
            String desc = rs.getString("descr");
            List<TourStopDTO> stops = loadStops(conn, tourId);
            return new RecommendedTourDTO(tourId, cid, desc, stops);
        }
    }

    private List<TourStopDTO> loadStops(Connection conn, int tourId) throws Exception {
        List<TourStopDTO> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_STOPS)) {
            ps.setInt(1, tourId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new TourStopDTO(
                        rs.getInt("order_idx"),
                        rs.getInt("recommended_minutes"),
                        rs.getString("place_name"),
                        rs.getString("site_name"),
                        rs.getString("category")));
            }
        }
        return out;
    }

    /** First tour row for city, else insert new tour with this description only. */
    public void upsertRecommendedTourSummary(SaveTourPayload p) throws Exception {
        if (p.getCityId() <= 0) throw new IllegalArgumentException("city id required");
        String desc = p.getDescription();
        try (Connection conn = DB.getConnection()) {
            Integer tourId = null;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT tour_id FROM tour WHERE city_id = ? ORDER BY tour_id ASC LIMIT 1")) {
                ps.setInt(1, p.getCityId());
                ResultSet rs = ps.executeQuery();
                if (rs.next()) tourId = rs.getInt(1);
            }
            if (tourId == null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO tour (city_id, description) VALUES (?, ?)")) {
                    ps.setInt(1, p.getCityId());
                    ps.setString(2, desc);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE tour SET description = ? WHERE tour_id = ?")) {
                    ps.setString(1, desc);
                    ps.setInt(2, tourId);
                    ps.executeUpdate();
                }
            }
        }
    }
}
