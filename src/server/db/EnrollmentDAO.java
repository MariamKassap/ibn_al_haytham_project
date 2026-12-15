package server.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Registration, dropping, class lists and grades. */
public class EnrollmentDAO {

    /**
     * One lock shared by ALL client threads (static = one object for the whole server).
     * Only one thread at a time can be inside the "check seats -> insert" section.
     */
    private static final Object REGISTRATION_LOCK = new Object();

    /**
     * Registers a student in a course.
     *
     * The "last seat" problem: students A and B both see 1 seat left and click Register at the same time.
     * Without protection both threads pass "enrolled < capacity" and both get inserted -> course over capacity.
     *
     * We protect it twice:
     *  1) synchronized (REGISTRATION_LOCK): inside this server only one thread runs this block at a time.
     *  2) A DB transaction with SELECT ... FOR UPDATE: MySQL locks the course row until commit, which
     *     would still protect us if we ran two servers against the same database.
     */
    public void register(int studentId, int courseId) throws SQLException, BusinessException {
        synchronized (REGISTRATION_LOCK) {
            try (Connection c = DBConnection.get()) {
                c.setAutoCommit(false);           // start transaction
                try {
                    // 1) lock the course row and read its capacity
                    List<String[]> course = DBConnection.query(c,
                            "SELECT capacity FROM courses WHERE course_id = ? FOR UPDATE", courseId);
                    if (course.isEmpty()) throw new BusinessException("Course not found");
                    int capacity = Integer.parseInt(course.get(0)[0]);

                    // 2) duplicate registration?
                    List<String[]> existing = DBConnection.query(c,
                            "SELECT status FROM enrollments WHERE student_id = ? AND course_id = ?", studentId, courseId);
                    if (!existing.isEmpty() && existing.get(0)[0].equals("ENROLLED")) {
                        throw new BusinessException("You are already registered in this course");
                    }

                    // 3) any seat left?
                    int enrolled = Integer.parseInt(DBConnection.query(c,
                            "SELECT COUNT(*) FROM enrollments WHERE course_id = ? AND status = 'ENROLLED'", courseId).get(0)[0]);
                    if (enrolled >= capacity) throw new BusinessException("Sorry, this course is full");

                    // 4) insert, or re-activate a row the student dropped earlier
                    if (existing.isEmpty()) {
                        DBConnection.update(c, "INSERT INTO enrollments (student_id, course_id) VALUES (?, ?)",
                                studentId, courseId);
                    } else {
                        DBConnection.update(c,
                                "UPDATE enrollments SET status = 'ENROLLED', enrollment_date = NOW() " +
                                "WHERE student_id = ? AND course_id = ?", studentId, courseId);
                    }
                    c.commit();                   // everything OK -> save
                } catch (SQLException | BusinessException e) {
                    DBConnection.rollback(c);     // anything failed -> undo everything
                    throw e;
                }
            }
        }
    }

    /** A student can drop a course only if no grade was given yet. */
    public void drop(int studentId, int courseId) throws SQLException, BusinessException {
        List<String[]> rows = DBConnection.query(
                "SELECT e.enrollment_id, g.grade_id FROM enrollments e " +
                "LEFT JOIN grades g ON g.enrollment_id = e.enrollment_id " +
                "WHERE e.student_id = ? AND e.course_id = ? AND e.status = 'ENROLLED'", studentId, courseId);
        if (rows.isEmpty()) throw new BusinessException("You are not registered in this course");
        if (!rows.get(0)[1].isEmpty()) throw new BusinessException("You can't drop a course that already has a grade");
        DBConnection.update("UPDATE enrollments SET status = 'DROPPED' WHERE enrollment_id = ?", rows.get(0)[0]);
    }

    /** [course_id, course_name, instructor, schedule, enrollment_date] */
    public List<String[]> myCourses(int studentId) throws SQLException {
        return DBConnection.query(
                "SELECT c.course_id, c.course_name, COALESCE(u.full_name, '(unassigned)'), c.schedule, " +
                "       DATE_FORMAT(e.enrollment_date, '%Y-%m-%d') " +
                "FROM enrollments e JOIN courses c ON c.course_id = e.course_id " +
                "LEFT JOIN instructors i ON i.instructor_id = c.instructor_id " +
                "LEFT JOIN users u       ON u.user_id = i.user_id " +
                "WHERE e.student_id = ? AND e.status = 'ENROLLED' ORDER BY c.course_name", studentId);
    }

    /** [course_name, grade, letter, remarks] — grade is empty if not graded yet. */
    public List<String[]> grades(int studentId) throws SQLException {
        return DBConnection.query(
                "SELECT c.course_name, COALESCE(g.grade, ''), " +
                "       CASE WHEN g.grade IS NULL THEN 'Pending' " +
                "            WHEN g.grade >= 90 THEN 'A' WHEN g.grade >= 80 THEN 'B' " +
                "            WHEN g.grade >= 70 THEN 'C' WHEN g.grade >= 60 THEN 'D' ELSE 'F' END, " +
                "       COALESCE(g.remarks, '') " +
                "FROM enrollments e JOIN courses c ON c.course_id = e.course_id " +
                "LEFT JOIN grades g ON g.enrollment_id = e.enrollment_id " +
                "WHERE e.student_id = ? AND e.status = 'ENROLLED' ORDER BY c.course_name", studentId);
    }

    /**
     * Students of one course: [enrollment_id, student_id, full_name, department, academic_year, grade, remarks]
     * instructorId = null means "admin, no ownership check".
     */
    public List<String[]> classList(int courseId, Integer instructorId) throws SQLException, BusinessException {
        if (instructorId != null) checkTeaches(instructorId, courseId);
        return DBConnection.query(
                "SELECT e.enrollment_id, s.student_id, u.full_name, s.department, s.academic_year, " +
                "       COALESCE(g.grade, ''), COALESCE(g.remarks, '') " +
                "FROM enrollments e " +
                "JOIN students s ON s.student_id = e.student_id " +
                "JOIN users u    ON u.user_id = s.user_id " +
                "LEFT JOIN grades g ON g.enrollment_id = e.enrollment_id " +
                "WHERE e.course_id = ? AND e.status = 'ENROLLED' ORDER BY u.full_name", courseId);
    }

    /** Insert or update a grade. The instructor must teach the course of that enrollment. */
    public void updateGrade(int instructorId, int enrollmentId, String grade, String remarks)
            throws SQLException, BusinessException {
        double value = Validation.grade(grade);
        List<String[]> rows = DBConnection.query(
                "SELECT e.enrollment_id FROM enrollments e JOIN courses c ON c.course_id = e.course_id " +
                "WHERE e.enrollment_id = ? AND c.instructor_id = ? AND e.status = 'ENROLLED'",
                enrollmentId, instructorId);
        if (rows.isEmpty()) throw new BusinessException("This student is not in one of your courses");

        DBConnection.update(
                "INSERT INTO grades (enrollment_id, grade, remarks) VALUES (?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE grade = VALUES(grade), remarks = VALUES(remarks)",
                enrollmentId, value, remarks);
    }

    private void checkTeaches(int instructorId, int courseId) throws SQLException, BusinessException {
        if (DBConnection.query("SELECT 1 FROM courses WHERE course_id = ? AND instructor_id = ?",
                courseId, instructorId).isEmpty()) {
            throw new BusinessException("You don't teach this course");
        }
    }
}
