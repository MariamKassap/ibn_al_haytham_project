package server.db;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Opens JDBC connections using the settings in db.properties.
 *
 * Every call to get() returns a NEW connection. Each client thread uses its own connection,
 * so threads never share a Connection object (a Connection is not safe to share between threads).
 * Always use it in try-with-resources so it gets closed.
 */
public final class DBConnection {
    private static final Properties CONFIG = new Properties();

    static {
        try (FileInputStream in = new FileInputStream("db.properties")) {
            CONFIG.load(in);
        } catch (IOException e) {
            System.err.println("Could not read db.properties (run the server from the project folder): " + e.getMessage());
        }
    }

    private DBConnection() {}

    public static Connection get() throws SQLException {
        try {
            return DriverManager.getConnection(
                    CONFIG.getProperty("db.url", "jdbc:mysql://localhost:3306/university_db"),
                    CONFIG.getProperty("db.user", "root"),
                    CONFIG.getProperty("db.password", ""));
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("No suitable driver")) {
                throw new SQLException("MySQL JDBC driver not found: put mysql-connector-j-*.jar in the lib folder.", e);
            }
            throw e;
        }
    }

    public static String config(String key, String def) {
        return CONFIG.getProperty(key, def);
    }

    // ------------------------------------------------------------------
    // Small helpers so every DAO doesn't repeat the same JDBC boilerplate.
    // They ALWAYS use PreparedStatement with ? placeholders (no SQL injection).
    // ------------------------------------------------------------------

    /** Fill the ? placeholders in order. */
    static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
    }

    /** Run a SELECT and return every row as String[] (null values become ""). */
    static List<String[]> query(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                List<String[]> rows = new ArrayList<>();
                while (rs.next()) {
                    String[] row = new String[cols];
                    for (int i = 0; i < cols; i++) {
                        String v = rs.getString(i + 1);
                        row[i] = v == null ? "" : v;
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    /** Same as query() but opens and closes its own connection. */
    static List<String[]> query(String sql, Object... params) throws SQLException {
        try (Connection c = get()) {
            return query(c, sql, params);
        }
    }

    /** Run INSERT / UPDATE / DELETE and return how many rows changed. */
    static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    static int update(String sql, Object... params) throws SQLException {
        try (Connection c = get()) {
            return update(c, sql, params);
        }
    }

    /** Roll back quietly (used inside catch blocks). */
    static void rollback(Connection c) {
        try { c.rollback(); } catch (SQLException ignored) {}
    }
}
