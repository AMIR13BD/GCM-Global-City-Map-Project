package server.db;

import common.dto.CityDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class CityRepository {

    private static final String SQL_GET_CITIES =
            "SELECT c.city_id, c.name, COUNT(m.map_id) AS maps_count, p.one_time_price " +
                    "FROM cities c " +
                    "LEFT JOIN maps m ON m.city_id = c.city_id " +
                    "JOIN city_price p ON p.city_id = c.city_id " +
                    "GROUP BY c.city_id, c.name, p.one_time_price " +
                    "ORDER BY c.name";

    public List<CityDTO> getCities() throws Exception {
        List<CityDTO> out = new ArrayList<>();

        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_GET_CITIES);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int cityId = rs.getInt("city_id");
                String name = rs.getString("name");
                int mapsCount = rs.getInt("maps_count");
                double price = rs.getDouble("one_time_price");

                out.add(new CityDTO(cityId, name, mapsCount, price));
            }
        }

        return out;
    }
}
