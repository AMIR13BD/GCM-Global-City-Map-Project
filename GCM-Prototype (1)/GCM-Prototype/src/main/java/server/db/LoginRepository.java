package server.db;

import common.dto.MapDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class LoginRepository {

    private static final String SQL_LOGIN =
            "SELECT user_id " +
                    "FROM user " +
                    "WHERE email = ? and password = ? ";

    public boolean loginUser(String email, String password) throws Exception {
        boolean out = false;

        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LOGIN)) {

            ps.setString(1, email);
            ps.setString(2, password);

            try (ResultSet rs = ps.executeQuery()) {
                if(rs.next()) {
                    out = true;
                }
            }
        }

        return out;
    }
}
