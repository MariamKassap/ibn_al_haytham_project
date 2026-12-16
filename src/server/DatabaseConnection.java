package server;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

// Only the SERVER uses this class. The client never talks to the database.
public class DatabaseConnection {
    private static String url;
    private static String user;
    private static String password;

    // runs once: read the settings from db.properties
    static {
        Properties props = new Properties();
        try (FileInputStream file = new FileInputStream("db.properties")) {
            props.load(file);
        } catch (IOException e) {
            System.out.println("Could not read db.properties: " + e.getMessage());
        }
        url = props.getProperty("db.url", "jdbc:mysql://localhost:3306/university_db");
        user = props.getProperty("db.user", "root");
        password = props.getProperty("db.password", "");
    }

    // Every call gives a NEW connection, so every client thread has its own one
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    // We never save the real password, only its SHA-256 hash
    // (gives the same result as MySQL's SHA2('1234', 256) used in schema.sql)
    public static String hash(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
