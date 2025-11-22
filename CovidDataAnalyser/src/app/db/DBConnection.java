package app.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Handles connection between Java and MySQL database (via JDBC).
 */
public class DBConnection {
    // Connection details — update password if you set one in XAMPP/phpMyAdmin
    private static final String URL = "jdbc:mysql://localhost:3306/covid_analysis?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PASS = "";

    /**
     * Opens and returns a connection to MySQL.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}


