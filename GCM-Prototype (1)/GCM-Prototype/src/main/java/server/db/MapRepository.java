package server.db;

import common.dto.MapDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class MapRepository {

    private static final String SQL_GET_CITY_MAPS =
            "SELECT map_id, title, short_description " +
                    "FROM maps " +
                    "WHERE city_id = ? " +
                    "ORDER BY title";

    public List<MapDTO> getMapsByCity(int cityId) throws Exception {
        List<MapDTO> out = new ArrayList<>();

        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_GET_CITY_MAPS)) {

            ps.setInt(1, cityId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int mapId = rs.getInt("map_id");
                    String title = rs.getString("title");
                    String desc = rs.getString("short_description");
                    out.add(new MapDTO(mapId, title, desc));
                }
            }
        }

        return out;
    }
}
