package server.db;

public final class DBConfig {

    private DBConfig() {}

    public static final String URL =
            "jdbc:mysql://localhost:3306/gcm_proto?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    public static final String USER = "root";
    public static final String PASSWORD = "Mysql221!!";
}
