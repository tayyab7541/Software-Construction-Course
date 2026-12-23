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
    private static final String LOCAL_URL = "jdbc:mysql://localhost:3306/qau_student_management";
    private static final String LOCAL_USER = "root";
    private static final String LOCAL_PASSWORD = "";

    private DBConnection() {
    }

    public static Connection getConnection() throws SQLException {
        String url = environmentOrDefault(URL_ENV, LOCAL_URL);
        String user = environmentOrDefault(USER_ENV, LOCAL_USER);
        String password = environmentOrDefault(PASSWORD_ENV, LOCAL_PASSWORD);

        if (!url.startsWith("jdbc:mysql://")) {
            throw new SQLException(URL_ENV + " must be a MySQL JDBC URL.");
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static String environmentOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null ? defaultValue : value;
    }
}
