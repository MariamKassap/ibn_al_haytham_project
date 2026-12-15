package server.db;

import java.sql.SQLException;
import java.util.List;

/** BONUS: records important admin actions. */
public class AuditDAO {

    /** Logging must never break the real operation, so errors are only printed. */
    public void log(int userId, String action) {
        try {
            DBConnection.update("INSERT INTO audit_log (user_id, action) VALUES (?, ?)", userId, action);
        } catch (SQLException e) {
            System.err.println("Audit log failed: " + e.getMessage());
        }
    }

    /** Latest 200 entries: [time, username, action] */
    public List<String[]> latest() throws SQLException {
        return DBConnection.query(
                "SELECT DATE_FORMAT(a.created_at, '%Y-%m-%d %H:%i:%s'), COALESCE(u.username, '(deleted)'), a.action " +
                "FROM audit_log a LEFT JOIN users u ON u.user_id = a.user_id " +
                "ORDER BY a.log_id DESC LIMIT 200");
    }
}
