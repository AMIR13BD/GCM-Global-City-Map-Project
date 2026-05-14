package server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;

public class PricingRepository {

    private static final String SQL_UPDATE_CITY_PRICE =
            "UPDATE city_price SET one_time_price = ? WHERE city_id = ?";

    public boolean updateCityPrice(int cityId, double newPrice) throws Exception {
        if (newPrice <= 0) {
            throw new IllegalArgumentException("Price must be positive.");
        }

        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_CITY_PRICE)) {

            ps.setDouble(1, newPrice);
            ps.setInt(2, cityId);

            int affected = ps.executeUpdate();
            return affected == 1;
        }
    }
}
