package vrqualitycontrol;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConfig {
    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/vr_quality_control";
    private static final String DEFAULT_USER = "postgres";

    private final String url;
    private final String user;
    private final String password;

    public DatabaseConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static DatabaseConfig fromEnv() {
        String url = System.getenv("DB_URL");
        if (url == null || url.isBlank()) {
            url = DEFAULT_URL;
        }
        String user = System.getenv("DB_USER");
        if (user == null || user.isBlank()) {
            user = DEFAULT_USER;
        }
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Задайте переменную окружения DB_PASSWORD.");
        }
        return new DatabaseConfig(url, user, password);
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }
}