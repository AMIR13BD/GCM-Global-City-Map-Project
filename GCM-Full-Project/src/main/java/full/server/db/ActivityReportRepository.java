package full.server.db;

import full.dto.ActivityReportRowDTO;
import server.db.DB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** Per-city activity stats for admin report: maps, one-time, subscriptions, renewals, views, downloads. */
public class ActivityReportRepository {

    /** Per-city: maps count, one-time purchases, subscriptions. Optional cityId to filter. */
    public List<ActivityReportRowDTO> getReport(Integer cityIdFilter) throws Exception {
        List<ActivityReportRowDTO> out = new ArrayList<>();
        String sql =
            "SELECT c.city_id, c.name AS city_name, " +
            "  COUNT(DISTINCT m.map_id) AS maps_count, " +
            "  SUM(CASE WHEN p.purchase_type = 'ONETIME' THEN 1 ELSE 0 END) AS one_time, " +
            "  SUM(CASE WHEN p.purchase_type = 'SUBSCRIPTION' THEN 1 ELSE 0 END) AS subs " +
            "FROM cities c " +
            "LEFT JOIN maps m ON m.city_id = c.city_id " +
            "LEFT JOIN purchase p ON p.city_id = c.city_id " +
            (cityIdFilter != null ? "WHERE c.city_id = ? " : "") +
            "GROUP BY c.city_id, c.name " +
            "ORDER BY c.name";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (cityIdFilter != null) ps.setInt(1, cityIdFilter);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int cityId = rs.getInt("city_id");
                String cityName = rs.getString("city_name");
                int mapsCount = rs.getInt("maps_count");
                int oneTime = rs.getInt("one_time");
                int subs = rs.getInt("subs");
                int renewals = 0;
                int views = 0;
                int downloads = 0;
                try {
                    String ds = "SELECT COALESCE(SUM(renewals),0), COALESCE(SUM(views),0), COALESCE(SUM(downloads),0) FROM daily_stats WHERE city_id = ?";
                    try (PreparedStatement ps2 = conn.prepareStatement(ds)) {
                        ps2.setInt(1, cityId);
                        ResultSet rs2 = ps2.executeQuery();
                        if (rs2.next()) {
                            renewals = rs2.getInt(1);
                            views = rs2.getInt(2);
                            downloads = rs2.getInt(3);
                        }
                    }
                } catch (Exception ignored) { }
                out.add(new ActivityReportRowDTO(cityId, cityName, mapsCount, oneTime, subs, renewals, views, downloads));
            }
        }
        return out;
    }
}
