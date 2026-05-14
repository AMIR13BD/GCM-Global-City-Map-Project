package server.db;

import java.sql.Connection;

public class DbSmokeTest {

    public static void main(String[] args) {
        try (Connection conn = DB.getConnection()) {
            System.out.println("DB connection OK. Catalog = " + conn.getCatalog());
        } catch (Exception e) {
            System.out.println("DB connection FAILED");
            e.printStackTrace();
        }
    }
}
