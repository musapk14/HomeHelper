package db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
//database connection conect to the db semester_project
public class DatabaseConnection {
    // Configuration  update these to match your local MySQL setup
    private static final String URL      = System.getProperty(
        "homehelper.db.url",
        envOrDefault("HOMEHELPER_DB_URL",
            "jdbc:mysql://localhost:3306/semester_project"
          + "?useSSL=false"
          + "&allowPublicKeyRetrieval=true"
          + "&serverTimezone=UTC")
    );
    private static final String USER     = System.getProperty(
        "homehelper.db.user",
        envOrDefault("HOMEHELPER_DB_USER", "root")
    );
    private static final String PASSWORD = System.getProperty(
        "homehelper.db.password",
        envOrDefault("HOMEHELPER_DB_PASSWORD", envOrDefault("DB_PASSWORD", "changeme"))
    );
    private static DatabaseConnection instance = null;
    private Connection connection = null;

    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value;
    }
    // Private constructor  loads driver and opens connection once
    private DatabaseConnection() {
        try {
            // Explicitly load the MySQL JDBC driver (required for some JDK versions)
            Class.forName("com.mysql.cj.jdbc.Driver");
            this.connection = DriverManager.getConnection(URL, USER, PASSWORD);
            System.out.println("[DB] Connection established to semester_project.");
        } catch (ClassNotFoundException e) {
            System.err.println("[DB] ERROR: MySQL JDBC Driver not found.");
            System.err.println("     Make sure mysqlconnector.jar is in your /lib folder.");
            e.printStackTrace();
        } catch (SQLException e) {
            System.err.println("[DB] ERROR: Failed to connect to the database.");
            System.err.println("     Check the configured DB URL, username, and password.");
            e.printStackTrace();
        }
    }
    // getInstance()  creates the singleton on first call, returns it
    // Thread-safe via synchronized keyword
    public static synchronized DatabaseConnection getInstance() {
        if (instance == null || isConnectionClosed()) {
            instance = new DatabaseConnection();
        }
        return instance;
    }
    // getConnection()  returns the active JDBC connection
    public Connection getConnection() {
        return connection;
    }
    // isConnectionClosed()  internal health check
    private static boolean isConnectionClosed() {
        try {
            return instance.connection == null || instance.connection.isClosed();
        } catch (SQLException e) {
            return true;
        }
    }
    // Resource-closing helpers Closes a ResultSet safely. Pass null  nothing happens.
    public static void close(ResultSet rs) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException e) {
                System.err.println("[DB] Warning: Failed to close ResultSet.");
                e.printStackTrace();
            }
        }
    }
    public static void close(Statement stmt) {
        if (stmt != null) {
            try {
                stmt.close();
            } catch (SQLException e) {
                System.err.println("[DB] Warning: Failed to close Statement.");
                e.printStackTrace();
            }
        }
    }

    /**
     * Closes both a Statement and a ResultSet in one call.
     * Typical usage in DAO finally blocks.
     */
    public static void close(Statement stmt, ResultSet rs) {
        close(rs);
        close(stmt);
    }
    /**
     * Fully closes the connection and resets the singleton.
     */
    public static void shutdown() {
        if (instance != null && !isConnectionClosed()) {
            try {
                instance.connection.close();
                System.out.println("[DB] Connection closed.");
            } catch (SQLException e) {
                System.err.println("[DB] Warning: Failed to close connection on shutdown.");
                e.printStackTrace();
            } finally {
                instance = null;
            }
        }
    }
}
