package scr.Database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens database connections using credentials supplied by the deployment
 * environment. Application code must not embed database credentials.
 */
public final class DBConnection {

    private static final String URL_ENV = "QAU_DB_URL";
    private static final String USER_ENV = "QAU_DB_USER";
    private static final String PASSWORD_ENV = "QAU_DB_PASSWORD";

    private DBConnection() {
    }

    public static Connection getConnection() throws SQLException {
        String url = requiredEnvironmentVariable(URL_ENV);
        String user = requiredEnvironmentVariable(USER_ENV);
        String password = requiredEnvironmentVariable(PASSWORD_ENV);

        if (!url.startsWith("jdbc:mysql://")) {
            throw new SQLException(URL_ENV + " must be a MySQL JDBC URL.");
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static String requiredEnvironmentVariable(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.trim().isEmpty()) {
            throw new SQLException("Required database setting " + name + " is not configured.");
        }
        return value;
    }
}
