package server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.List;

import server.PasswordUtil;

/** All SQL about users, students and instructors. */
public class UserDAO {

    /**
     * Checks username + password.
     * Returns one row: [user_id, role, full_name, student_id or instructor_id (0 for admin)]
     */
    public String[] login(String username, String password) throws SQLException, BusinessException {
        List<String[]> rows = DBConnection.query(
                "SELECT u.user_id, u.role, u.full_name, COALESCE(s.student_id, i.instructor_id, 0) " +
                "FROM users u " +
                "LEFT JOIN students s    ON s.user_id = u.user_id " +
                "LEFT JOIN instructors i ON i.user_id = u.user_id " +
                "WHERE u.username = ? AND u.password_hash = ?",
                username, PasswordUtil.hash(password));
        if (rows.isEmpty()) throw new BusinessException("Wrong username or password");
        return rows.get(0);
    }

    /** [username, full_name, email, role, department, academic_year] */
    public List<String[]> getProfile(int userId) throws SQLException {
        return DBConnection.query(
                "SELECT u.username, u.full_name, u.email, u.role, " +
                "       COALESCE(s.department, i.department, ''), COALESCE(s.academic_year, '') " +
                "FROM users u " +
                "LEFT JOIN students s    ON s.user_id = u.user_id " +
                "LEFT JOIN instructors i ON i.user_id = u.user_id " +
                "WHERE u.user_id = ?", userId);
    }

    /** Users may change only their own e-mail (and password, below). */
    public void updateEmail(int userId, String email) throws SQLException, BusinessException {
        Validation.email(email);
        try {
            DBConnection.update("UPDATE users SET email = ? WHERE user_id = ?", email, userId);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new BusinessException("This e-mail is already used by another account");
        }
    }

    public void changePassword(int userId, String oldPassword, String newPassword) throws SQLException, BusinessException {
        Validation.password(newPassword);
        int changed = DBConnection.update(
                "UPDATE users SET password_hash = ? WHERE user_id = ? AND password_hash = ?",
                PasswordUtil.hash(newPassword), userId, PasswordUtil.hash(oldPassword));
        if (changed == 0) throw new BusinessException("Current password is wrong");
    }

    /**
     * Admin list. Same columns for both roles:
     * [user_id, username, full_name, email, department, academic_year, student_id/instructor_id]
     */
    public List<String[]> listUsers(String role) throws SQLException {
        return DBConnection.query(
                "SELECT u.user_id, u.username, u.full_name, u.email, " +
                "       COALESCE(s.department, i.department, ''), COALESCE(s.academic_year, ''), " +
                "       COALESCE(s.student_id, i.instructor_id, '') " +
                "FROM users u " +
                "LEFT JOIN students s    ON s.user_id = u.user_id " +
                "LEFT JOIN instructors i ON i.user_id = u.user_id " +
                "WHERE u.role = ? ORDER BY u.user_id", role);
    }

    /** [instructor_id, full_name, department] — used by combo boxes. */
    public List<String[]> listInstructors() throws SQLException {
        return DBConnection.query(
                "SELECT i.instructor_id, u.full_name, i.department FROM instructors i " +
                "JOIN users u ON u.user_id = i.user_id ORDER BY u.full_name");
    }

    /**
     * Creates a user AND its students/instructors row.
     * Both inserts are in ONE transaction: either both succeed or neither does.
     */
    public int addUser(String username, String password, String fullName, String email,
                       String role, String department, String academicYear) throws SQLException, BusinessException {
        Validation.notEmpty(username, "Username");
        Validation.password(password);
        Validation.notEmpty(fullName, "Full name");
        Validation.email(email);
        Validation.role(role);
        if (!role.equals("ADMIN")) Validation.notEmpty(department, "Department");
        int year = role.equals("STUDENT") ? Validation.academicYear(academicYear) : 0;

        try (Connection c = DBConnection.get()) {
            c.setAutoCommit(false);
            try {
                int userId;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO users (username, password_hash, full_name, email, role) VALUES (?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    DBConnection.bind(ps, username.trim(), PasswordUtil.hash(password), fullName.trim(),
                            emptyToNull(email), role);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        userId = keys.getInt(1);
                    }
                }
                if (role.equals("STUDENT")) {
                    DBConnection.update(c, "INSERT INTO students (user_id, department, academic_year) VALUES (?, ?, ?)",
                            userId, department.trim(), year);
                } else if (role.equals("INSTRUCTOR")) {
                    DBConnection.update(c, "INSERT INTO instructors (user_id, department) VALUES (?, ?)",
                            userId, department.trim());
                }
                c.commit();
                return userId;
            } catch (SQLIntegrityConstraintViolationException e) {
                DBConnection.rollback(c);
                throw new BusinessException("Username or e-mail already exists");
            } catch (SQLException e) {
                DBConnection.rollback(c);
                throw e;
            }
        }
    }

    /** Updates name/e-mail/department/year, and the password only when newPassword is not empty. */
    public void updateUser(int userId, String fullName, String email, String department,
                           String academicYear, String newPassword) throws SQLException, BusinessException {
        Validation.notEmpty(fullName, "Full name");
        Validation.email(email);
        if (!newPassword.isEmpty()) Validation.password(newPassword);

        try (Connection c = DBConnection.get()) {
            c.setAutoCommit(false);
            try {
                List<String[]> found = DBConnection.query(c, "SELECT role FROM users WHERE user_id = ?", userId);
                if (found.isEmpty()) throw new BusinessException("User not found");
                String role = found.get(0)[0];

                DBConnection.update(c, "UPDATE users SET full_name = ?, email = ? WHERE user_id = ?",
                        fullName.trim(), emptyToNull(email), userId);
                if (!newPassword.isEmpty()) {
                    DBConnection.update(c, "UPDATE users SET password_hash = ? WHERE user_id = ?",
                            PasswordUtil.hash(newPassword), userId);
                }
                if (role.equals("STUDENT")) {
                    DBConnection.update(c, "UPDATE students SET department = ?, academic_year = ? WHERE user_id = ?",
                            department.trim(), Validation.academicYear(academicYear), userId);
                } else if (role.equals("INSTRUCTOR")) {
                    DBConnection.update(c, "UPDATE instructors SET department = ? WHERE user_id = ?",
                            department.trim(), userId);
                }
                c.commit();
            } catch (SQLIntegrityConstraintViolationException e) {
                DBConnection.rollback(c);
                throw new BusinessException("This e-mail is already used by another account");
            } catch (SQLException | BusinessException e) {
                DBConnection.rollback(c);
                throw e;
            }
        }
    }

    /** ON DELETE CASCADE in the schema also removes the student/instructor row and their enrollments. */
    public void deleteUser(int userId) throws SQLException, BusinessException {
        if (DBConnection.update("DELETE FROM users WHERE user_id = ?", userId) == 0) {
            throw new BusinessException("User not found");
        }
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
