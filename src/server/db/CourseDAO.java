package server.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** All SQL about courses. */
public class CourseDAO {

    /** Number of students currently ENROLLED in a course (used in several queries). */
    private static final String ENROLLED_COUNT =
            "(SELECT COUNT(*) FROM enrollments e WHERE e.course_id = c.course_id AND e.status = 'ENROLLED')";

    /**
     * Course list with search on name, department or instructor.
     * [course_id, course_name, department, instructor, schedule, capacity, enrolled, seats_left]
     */
    public List<String[]> search(String text) throws SQLException {
        String like = "%" + (text == null ? "" : text.trim()) + "%";
        return DBConnection.query(
                "SELECT c.course_id, c.course_name, c.department, COALESCE(u.full_name, '(unassigned)'), " +
                "       c.schedule, c.capacity, " + ENROLLED_COUNT + ", c.capacity - " + ENROLLED_COUNT + " " +
                "FROM courses c " +
                "LEFT JOIN instructors i ON i.instructor_id = c.instructor_id " +
                "LEFT JOIN users u       ON u.user_id = i.user_id " +
                "WHERE c.course_name LIKE ? OR c.department LIKE ? OR u.full_name LIKE ? " +
                "ORDER BY c.course_id", like, like, like);
    }

    /**
     * One course with everything the details screen needs.
     * [course_id, course_name, description, department, instructor, schedule, capacity, enrolled, seats_left, instructor_id]
     */
    public String[] details(int courseId) throws SQLException, BusinessException {
        List<String[]> rows = DBConnection.query(
                "SELECT c.course_id, c.course_name, c.description, c.department, " +
                "       COALESCE(u.full_name, '(unassigned)'), c.schedule, c.capacity, " +
                ENROLLED_COUNT + ", c.capacity - " + ENROLLED_COUNT + ", COALESCE(c.instructor_id, '') " +
                "FROM courses c " +
                "LEFT JOIN instructors i ON i.instructor_id = c.instructor_id " +
                "LEFT JOIN users u       ON u.user_id = i.user_id " +
                "WHERE c.course_id = ?", courseId);
        if (rows.isEmpty()) throw new BusinessException("Course not found");
        return rows.get(0);
    }

    /** Instructor's own courses: [course_id, course_name, schedule, capacity, enrolled] */
    public List<String[]> teachingCourses(int instructorId) throws SQLException {
        return DBConnection.query(
                "SELECT c.course_id, c.course_name, c.schedule, c.capacity, " + ENROLLED_COUNT + " " +
                "FROM courses c WHERE c.instructor_id = ? ORDER BY c.course_name", instructorId);
    }

    public int add(String name, String description, String department, String schedule,
                   String capacity, String instructorId) throws SQLException, BusinessException {
        Validation.notEmpty(name, "Course name");
        Validation.notEmpty(department, "Department");
        int cap = Validation.positiveInt(capacity, "Capacity");
        try (Connection c = DBConnection.get()) {
            DBConnection.update(c,
                    "INSERT INTO courses (course_name, description, department, schedule, capacity, instructor_id) " +
                    "VALUES (?, ?, ?, ?, ?, ?)",
                    name.trim(), description, department.trim(), schedule, cap, idOrNull(instructorId));
            return Integer.parseInt(DBConnection.query(c, "SELECT LAST_INSERT_ID()").get(0)[0]);
        } catch (SQLException e) {
            throw badInstructor(e);
        }
    }

    public void update(int courseId, String name, String description, String department, String schedule,
                       String capacity, String instructorId) throws SQLException, BusinessException {
        Validation.notEmpty(name, "Course name");
        Validation.notEmpty(department, "Department");
        int cap = Validation.positiveInt(capacity, "Capacity");

        // Capacity can't go below the number of students already registered.
        int enrolled = Integer.parseInt(details(courseId)[7]);
        if (cap < enrolled) {
            throw new BusinessException("Capacity can't be less than the " + enrolled + " students already registered");
        }
        try {
            DBConnection.update(
                    "UPDATE courses SET course_name = ?, description = ?, department = ?, schedule = ?, " +
                    "capacity = ?, instructor_id = ? WHERE course_id = ?",
                    name.trim(), description, department.trim(), schedule, cap, idOrNull(instructorId), courseId);
        } catch (SQLException e) {
            throw badInstructor(e);
        }
    }

    public void delete(int courseId) throws SQLException, BusinessException {
        if (DBConnection.update("DELETE FROM courses WHERE course_id = ?", courseId) == 0) {
            throw new BusinessException("Course not found");
        }
    }

    public void assignInstructor(int courseId, String instructorId) throws SQLException, BusinessException {
        try {
            if (DBConnection.update("UPDATE courses SET instructor_id = ? WHERE course_id = ?",
                    idOrNull(instructorId), courseId) == 0) {
                throw new BusinessException("Course not found");
            }
        } catch (SQLException e) {
            throw badInstructor(e);
        }
    }

    /**
     * Admin report, one row per course:
     * [course_id, course_name, instructor, capacity, enrolled, seats_left, graded, average_grade]
     */
    public List<String[]> reportSummary() throws SQLException {
        return DBConnection.query(
                "SELECT c.course_id, c.course_name, COALESCE(u.full_name, '(unassigned)'), c.capacity, " +
                ENROLLED_COUNT + ", c.capacity - " + ENROLLED_COUNT + ", " +
                "       (SELECT COUNT(*) FROM grades g JOIN enrollments e ON e.enrollment_id = g.enrollment_id " +
                "         WHERE e.course_id = c.course_id AND e.status = 'ENROLLED'), " +
                "       COALESCE((SELECT ROUND(AVG(g.grade), 2) FROM grades g JOIN enrollments e ON e.enrollment_id = g.enrollment_id " +
                "         WHERE e.course_id = c.course_id AND e.status = 'ENROLLED'), '-') " +
                "FROM courses c " +
                "LEFT JOIN instructors i ON i.instructor_id = c.instructor_id " +
                "LEFT JOIN users u       ON u.user_id = i.user_id " +
                "ORDER BY c.course_id");
    }

    private static Integer idOrNull(String id) throws BusinessException {
        if (id == null || id.isBlank()) return null;
        return Validation.positiveInt(id, "Instructor id");
    }

    /** A foreign-key error here means the instructor id does not exist; anything else is re-thrown. */
    private static BusinessException badInstructor(SQLException e) throws SQLException {
        if (e instanceof java.sql.SQLIntegrityConstraintViolationException) {
            return new BusinessException("That instructor does not exist");
        }
        throw e;
    }
}
