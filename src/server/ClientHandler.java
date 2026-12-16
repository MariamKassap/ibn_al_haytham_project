package server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Types;

import model.Course;
import model.Enrollment;
import model.Instructor;
import model.Student;
import model.User;

/*
 * One ClientHandler = one connected client, running on its own thread.
 *
 * Protocol (how client and server talk):
 *   - the client sends ONE line:   COMMAND;value1;value2...     e.g.  REGISTER_COURSE;3
 *   - the server answers with:     OK;message    or   ERROR;message
 *     and, for lists, one extra line per object (made by toLine() in the model classes)
 *       OK;
 *       1;Programming 3;...
 *       2;Data Structures;...
 */
public class ClientHandler implements Runnable {
    private Socket socket;

    // who is logged in on this connection (0 = nobody)
    private int userId = 0;
    private String role = "";
    private String fullName = "";
    private int studentId = 0;
    private int instructorId = 0;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            while (true) {
                String request = in.readUTF();          // wait for the next request
                System.out.println("[" + (userId == 0 ? "guest" : fullName) + "] " + request.split(";")[0]);
                String reply = handleRequest(request);
                out.writeUTF(reply);
            }
        } catch (IOException e) {
            // the client closed the window or the connection was lost
        } finally {
            logout();
            try { socket.close(); } catch (IOException ignored) { }
            System.out.println("Client disconnected");
        }
    }

    // ===================================================================
    //  Routing: read the command and call the right method
    // ===================================================================
    private String handleRequest(String request) {
        String[] p = request.split(";", -1);
        String command = p[0];

        try {
            if (command.equals("LOGIN")) return login(p[1], p[2]);
            if (userId == 0) return "ERROR;Please log in first";
            if (command.equals("LOGOUT")) { logout(); return "OK;Logged out"; }
            if (command.equals("GET_COURSES")) return getCourses(p[1]);

            // Role-based access: each role can only reach its own commands
            if (role.equals("STUDENT")) return studentCommand(command, p);
            if (role.equals("INSTRUCTOR")) return instructorCommand(command, p);
            if (role.equals("ADMIN")) return adminCommand(command, p);
            return "ERROR;Unknown role";

        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            return "ERROR;Invalid request";
        } catch (SQLException e) {
            System.out.println("SQL error: " + e.getMessage());
            return "ERROR;Database error: " + e.getMessage().replace("\n", " ");
        }
    }

    private String studentCommand(String command, String[] p) throws SQLException {
        switch (command) {
            case "REGISTER_COURSE": return registerCourse(studentId, Integer.parseInt(p[1]));
            case "DROP_COURSE":     return dropCourse(Integer.parseInt(p[1]));
            case "MY_COURSES":
            case "VIEW_GRADES":     return myCourses();
            case "GET_PROFILE":     return getProfile();
            case "UPDATE_PROFILE":  return updateEmail(p[1]);
            case "CHANGE_PASSWORD": return changePassword(p[1], p[2]);
            default: return "ERROR;You are not allowed to do this";
        }
    }

    private String instructorCommand(String command, String[] p) throws SQLException {
        switch (command) {
            case "MY_TEACHING_COURSES": return teachingCourses();
            case "CLASS_LIST":          return classList(Integer.parseInt(p[1]));
            case "UPDATE_GRADE":        return updateGrade(Integer.parseInt(p[1]), p[2], p[3]);
            default: return "ERROR;You are not allowed to do this";
        }
    }

    private String adminCommand(String command, String[] p) throws SQLException {
        switch (command) {
            case "GET_STUDENTS":      return getStudents();
            case "GET_INSTRUCTORS":   return getInstructors();
            case "ADD_STUDENT":       return addUser("STUDENT", p[1], p[2], p[3], p[4], p[5], Integer.parseInt(p[6]));
            case "ADD_INSTRUCTOR":    return addUser("INSTRUCTOR", p[1], p[2], p[3], p[4], p[5], 0);
            case "UPDATE_STUDENT":    return updateUser(Integer.parseInt(p[1]), p[2], p[3], p[4], Integer.parseInt(p[5]), p[6]);
            case "UPDATE_INSTRUCTOR": return updateUser(Integer.parseInt(p[1]), p[2], p[3], p[4], 0, p[5]);
            case "DELETE_USER":       return deleteUser(Integer.parseInt(p[1]));
            case "ADD_COURSE":        return saveCourse(0, p[1], p[2], p[3], p[4], p[5], Integer.parseInt(p[6]));
            case "UPDATE_COURSE":     return saveCourse(Integer.parseInt(p[1]), p[2], p[3], p[4], p[5], p[6], Integer.parseInt(p[7]));
            case "DELETE_COURSE":     return deleteCourse(Integer.parseInt(p[1]));
            case "REPORT":            return report();
            case "ONLINE_USERS":      return onlineUsers();
            default: return "ERROR;You are not allowed to do this";
        }
    }

    // ===================================================================
    //  Login / logout
    // ===================================================================
    private String login(String username, String password) throws SQLException {
        if (username.isBlank() || password.isEmpty()) return "ERROR;Username and password are required";
        logout();   // in case someone was already logged in on this connection

        String sql = "SELECT * FROM users WHERE username = ? AND password_hash = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, DatabaseConnection.hash(password));
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return "ERROR;Wrong username or password";

            userId = rs.getInt("user_id");
            role = rs.getString("role");
            fullName = rs.getString("full_name");
            User user = new User(userId, rs.getString("username"), fullName, rs.getString("email"), role);

            if (role.equals("STUDENT")) {
                studentId = queryInt(con, "SELECT student_id FROM students WHERE user_id = ?", userId);
            } else if (role.equals("INSTRUCTOR")) {
                instructorId = queryInt(con, "SELECT instructor_id FROM instructors WHERE user_id = ?", userId);
            }

            Server.onlineUsers.add(fullName + " (" + role + ")");
            System.out.println(fullName + " logged in as " + role);
            return "OK;Welcome " + fullName + "\n" + user.toLine();
        }
    }

    private void logout() {
        if (userId != 0) {
            Server.onlineUsers.remove(fullName + " (" + role + ")");
            System.out.println(fullName + " logged out");
        }
        userId = 0;
        role = "";
        fullName = "";
        studentId = 0;
        instructorId = 0;
    }

    // ===================================================================
    //  Courses (everyone)
    // ===================================================================
    private static final String COURSE_SELECT =
            "SELECT c.course_id, c.course_name, COALESCE(c.description, '') AS description, c.department, "
          + "       COALESCE(c.schedule, '') AS schedule, c.capacity, "
          + "       (SELECT COUNT(*) FROM enrollments e WHERE e.course_id = c.course_id AND e.status = 'ENROLLED') AS enrolled, "
          + "       COALESCE(c.instructor_id, 0) AS instructor_id, COALESCE(u.full_name, 'Not assigned') AS instructor_name "
          + "FROM courses c "
          + "LEFT JOIN instructors i ON c.instructor_id = i.instructor_id "
          + "LEFT JOIN users u ON i.user_id = u.user_id ";

    private String getCourses(String search) throws SQLException {
        String sql = COURSE_SELECT + "WHERE c.course_name LIKE ? OR c.department LIKE ? OR u.full_name LIKE ? "
                + "ORDER BY c.course_id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            String text = "%" + search + "%";
            ps.setString(1, text);
            ps.setString(2, text);
            ps.setString(3, text);
            return "OK;" + coursesToLines(ps.executeQuery());
        }
    }

    // turns every row into a Course object, then into a line of text
    private String coursesToLines(ResultSet rs) throws SQLException {
        StringBuilder lines = new StringBuilder();
        while (rs.next()) {
            Course c = new Course(rs.getInt("course_id"), rs.getString("course_name"), rs.getString("description"),
                    rs.getString("department"), rs.getString("schedule"), rs.getInt("capacity"),
                    rs.getInt("enrolled"), rs.getInt("instructor_id"), rs.getString("instructor_name"));
            lines.append("\n").append(c.toLine());
        }
        return lines.toString();
    }

    // ===================================================================
    //  Student
    // ===================================================================

    /*
     * The "last seat" problem: two students click Register on the last seat at the same moment.
     * Without protection both see "1 seat left" and both get registered.
     *
     * 1) static synchronized -> only ONE thread in the whole server can run this method at a time
     * 2) transaction + SELECT ... FOR UPDATE -> MySQL also locks the course row until we commit
     */
    private static synchronized String registerCourse(int studentId, int courseId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);   // start the transaction
            try {
                int capacity = queryInt(con, "SELECT capacity FROM courses WHERE course_id = ? FOR UPDATE", courseId);
                if (capacity == -1) {
                    con.rollback();
                    return "ERROR;Course not found";
                }

                // already registered?
                String status = null;
                PreparedStatement ps = con.prepareStatement(
                        "SELECT status FROM enrollments WHERE student_id = ? AND course_id = ?");
                ps.setInt(1, studentId);
                ps.setInt(2, courseId);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) status = rs.getString("status");
                if ("ENROLLED".equals(status)) {
                    con.rollback();
                    return "ERROR;You are already registered in this course";
                }

                // any seats left?
                int enrolled = queryInt(con,
                        "SELECT COUNT(*) FROM enrollments WHERE course_id = ? AND status = 'ENROLLED'", courseId);
                if (enrolled >= capacity) {
                    con.rollback();
                    return "ERROR;Sorry, this course is full";
                }

                // save (or re-activate an old dropped registration)
                if (status == null) {
                    ps = con.prepareStatement("INSERT INTO enrollments (student_id, course_id) VALUES (?, ?)");
                } else {
                    ps = con.prepareStatement("UPDATE enrollments SET status = 'ENROLLED', enrollment_date = NOW() "
                            + "WHERE student_id = ? AND course_id = ?");
                }
                ps.setInt(1, studentId);
                ps.setInt(2, courseId);
                ps.executeUpdate();

                con.commit();   // everything OK -> save
                return "OK;Registered successfully";
            } catch (SQLException e) {
                con.rollback(); // something failed -> undo everything
                throw e;
            }
        }
    }

    private String dropCourse(int courseId) throws SQLException {
        String sql = "SELECT e.enrollment_id, g.grade_id FROM enrollments e "
                + "LEFT JOIN grades g ON g.enrollment_id = e.enrollment_id "
                + "WHERE e.student_id = ? AND e.course_id = ? AND e.status = 'ENROLLED'";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) return "ERROR;You are not registered in this course";
            if (rs.getObject("grade_id") != null) return "ERROR;You can't drop a course that already has a grade";

            PreparedStatement update = con.prepareStatement(
                    "UPDATE enrollments SET status = 'DROPPED' WHERE enrollment_id = ?");
            update.setInt(1, rs.getInt("enrollment_id"));
            update.executeUpdate();
            return "OK;Course dropped";
        }
    }

    private static final String ENROLLMENT_SELECT =
            "SELECT e.enrollment_id, c.course_id, su.full_name AS student_name, c.course_name, "
          + "       COALESCE(iu.full_name, 'Not assigned') AS instructor_name, COALESCE(c.schedule, '') AS schedule, "
          + "       DATE(e.enrollment_date) AS enroll_date, COALESCE(g.grade, '') AS grade, COALESCE(g.remarks, '') AS remarks "
          + "FROM enrollments e "
          + "JOIN courses c ON e.course_id = c.course_id "
          + "JOIN students s ON e.student_id = s.student_id "
          + "JOIN users su ON s.user_id = su.user_id "
          + "LEFT JOIN instructors i ON c.instructor_id = i.instructor_id "
          + "LEFT JOIN users iu ON i.user_id = iu.user_id "
          + "LEFT JOIN grades g ON g.enrollment_id = e.enrollment_id "
          + "WHERE e.status = 'ENROLLED' ";

    // registered courses + grades of the logged-in student
    private String myCourses() throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(ENROLLMENT_SELECT + "AND e.student_id = ? ORDER BY c.course_name")) {
            ps.setInt(1, studentId);
            return "OK;" + enrollmentsToLines(ps.executeQuery());
        }
    }

    private String enrollmentsToLines(ResultSet rs) throws SQLException {
        StringBuilder lines = new StringBuilder();
        while (rs.next()) {
            Enrollment e = new Enrollment(rs.getInt("enrollment_id"), rs.getInt("course_id"),
                    rs.getString("student_name"), rs.getString("course_name"), rs.getString("instructor_name"),
                    rs.getString("schedule"), rs.getString("enroll_date"), rs.getString("grade"), rs.getString("remarks"));
            lines.append("\n").append(e.toLine());
        }
        return lines.toString();
    }

    private String getProfile() throws SQLException {
        String sql = "SELECT u.*, s.student_id, s.department, s.academic_year FROM users u "
                + "JOIN students s ON s.user_id = u.user_id WHERE u.user_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            rs.next();
            Student s = new Student(rs.getInt("user_id"), rs.getString("username"), rs.getString("full_name"),
                    rs.getString("email"), rs.getInt("student_id"), rs.getString("department"), rs.getInt("academic_year"));
            return "OK;\n" + s.toLine();
        }
    }

    private String updateEmail(String email) throws SQLException {
        if (!isValidEmail(email)) return "ERROR;Invalid e-mail address";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE users SET email = ? WHERE user_id = ?")) {
            ps.setString(1, email);
            ps.setInt(2, userId);
            ps.executeUpdate();
            return "OK;E-mail updated";
        } catch (SQLIntegrityConstraintViolationException e) {
            return "ERROR;This e-mail is already used";
        }
    }

    private String changePassword(String oldPassword, String newPassword) throws SQLException {
        if (newPassword.length() < 4) return "ERROR;New password must be at least 4 characters";
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ? AND password_hash = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, DatabaseConnection.hash(newPassword));
            ps.setInt(2, userId);
            ps.setString(3, DatabaseConnection.hash(oldPassword));
            if (ps.executeUpdate() == 0) return "ERROR;Current password is wrong";
            return "OK;Password changed";
        }
    }

    // ===================================================================
    //  Instructor
    // ===================================================================
    private String teachingCourses() throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(COURSE_SELECT + "WHERE c.instructor_id = ? ORDER BY c.course_name")) {
            ps.setInt(1, instructorId);
            return "OK;" + coursesToLines(ps.executeQuery());
        }
    }

    private String classList(int courseId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            int mine = queryInt(con, "SELECT COUNT(*) FROM courses WHERE course_id = ? AND instructor_id = ?",
                    courseId, instructorId);
            if (mine == 0) return "ERROR;You don't teach this course";

            PreparedStatement ps = con.prepareStatement(ENROLLMENT_SELECT + "AND c.course_id = ? ORDER BY su.full_name");
            ps.setInt(1, courseId);
            return "OK;" + enrollmentsToLines(ps.executeQuery());
        }
    }

    private String updateGrade(int enrollmentId, String gradeText, String remarks) throws SQLException {
        double grade;
        try {
            grade = Double.parseDouble(gradeText);
        } catch (NumberFormatException e) {
            return "ERROR;Grade must be a number";
        }
        if (grade < 0 || grade > 100) return "ERROR;Grade must be between 0 and 100";

        try (Connection con = DatabaseConnection.getConnection()) {
            // the instructor can only grade students in HIS/HER courses
            int mine = queryInt(con, "SELECT COUNT(*) FROM enrollments e JOIN courses c ON e.course_id = c.course_id "
                    + "WHERE e.enrollment_id = ? AND c.instructor_id = ? AND e.status = 'ENROLLED'", enrollmentId, instructorId);
            if (mine == 0) return "ERROR;This student is not in one of your courses";

            // insert the grade, or update it if this enrollment already has one
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO grades (enrollment_id, grade, remarks) VALUES (?, ?, ?) "
                  + "ON DUPLICATE KEY UPDATE grade = ?, remarks = ?");
            ps.setInt(1, enrollmentId);
            ps.setDouble(2, grade);
            ps.setString(3, remarks);
            ps.setDouble(4, grade);
            ps.setString(5, remarks);
            ps.executeUpdate();
            return "OK;Grade saved";
        }
    }

    // ===================================================================
    //  Admin: users
    // ===================================================================
    private String getStudents() throws SQLException {
        String sql = "SELECT u.*, s.student_id, s.department, s.academic_year FROM users u "
                + "JOIN students s ON s.user_id = u.user_id ORDER BY u.full_name";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            StringBuilder lines = new StringBuilder("OK;");
            while (rs.next()) {
                Student s = new Student(rs.getInt("user_id"), rs.getString("username"), rs.getString("full_name"),
                        rs.getString("email"), rs.getInt("student_id"), rs.getString("department"), rs.getInt("academic_year"));
                lines.append("\n").append(s.toLine());
            }
            return lines.toString();
        }
    }

    private String getInstructors() throws SQLException {
        String sql = "SELECT u.*, i.instructor_id, i.department FROM users u "
                + "JOIN instructors i ON i.user_id = u.user_id ORDER BY u.full_name";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            StringBuilder lines = new StringBuilder("OK;");
            while (rs.next()) {
                Instructor i = new Instructor(rs.getInt("user_id"), rs.getString("username"), rs.getString("full_name"),
                        rs.getString("email"), rs.getInt("instructor_id"), rs.getString("department"));
                lines.append("\n").append(i.toLine());
            }
            return lines.toString();
        }
    }

    // Adds a row in "users" AND in "students"/"instructors".
    // It is a transaction: both inserts succeed together or neither is saved.
    private String addUser(String newRole, String username, String password, String name, String email,
                           String department, int year) throws SQLException {
        if (username.isBlank() || name.isBlank() || department.isBlank()) return "ERROR;Please fill all the fields";
        if (password.length() < 4) return "ERROR;Password must be at least 4 characters";
        if (!isValidEmail(email)) return "ERROR;Invalid e-mail address";
        if (newRole.equals("STUDENT") && (year < 1 || year > 5)) return "ERROR;Academic year must be from 1 to 5";

        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO users (username, password_hash, full_name, email, role) VALUES (?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, username);
                ps.setString(2, DatabaseConnection.hash(password));
                ps.setString(3, name);
                ps.setString(4, email);
                ps.setString(5, newRole);
                ps.executeUpdate();
                ResultSet keys = ps.getGeneratedKeys();
                keys.next();
                int newUserId = keys.getInt(1);

                if (newRole.equals("STUDENT")) {
                    ps = con.prepareStatement("INSERT INTO students (user_id, department, academic_year) VALUES (?, ?, ?)");
                    ps.setInt(1, newUserId);
                    ps.setString(2, department);
                    ps.setInt(3, year);
                } else {
                    ps = con.prepareStatement("INSERT INTO instructors (user_id, department) VALUES (?, ?)");
                    ps.setInt(1, newUserId);
                    ps.setString(2, department);
                }
                ps.executeUpdate();

                con.commit();
                return "OK;" + (newRole.equals("STUDENT") ? "Student" : "Instructor") + " added";
            } catch (SQLIntegrityConstraintViolationException e) {
                con.rollback();
                return "ERROR;Username or e-mail already exists";
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // newPassword = "" means: keep the old password
    private String updateUser(int id, String name, String email, String department, int year, String newPassword)
            throws SQLException {
        if (name.isBlank() || department.isBlank()) return "ERROR;Please fill all the fields";
        if (!isValidEmail(email)) return "ERROR;Invalid e-mail address";
        if (!newPassword.isEmpty() && newPassword.length() < 4) return "ERROR;Password must be at least 4 characters";

        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                PreparedStatement ps = con.prepareStatement("UPDATE users SET full_name = ?, email = ? WHERE user_id = ?");
                ps.setString(1, name);
                ps.setString(2, email);
                ps.setInt(3, id);
                if (ps.executeUpdate() == 0) {
                    con.rollback();
                    return "ERROR;User not found";
                }

                if (!newPassword.isEmpty()) {
                    ps = con.prepareStatement("UPDATE users SET password_hash = ? WHERE user_id = ?");
                    ps.setString(1, DatabaseConnection.hash(newPassword));
                    ps.setInt(2, id);
                    ps.executeUpdate();
                }

                if (year > 0) {   // student
                    if (year > 5) { con.rollback(); return "ERROR;Academic year must be from 1 to 5"; }
                    ps = con.prepareStatement("UPDATE students SET department = ?, academic_year = ? WHERE user_id = ?");
                    ps.setString(1, department);
                    ps.setInt(2, year);
                    ps.setInt(3, id);
                } else {          // instructor
                    ps = con.prepareStatement("UPDATE instructors SET department = ? WHERE user_id = ?");
                    ps.setString(1, department);
                    ps.setInt(2, id);
                }
                ps.executeUpdate();

                con.commit();
                return "OK;Saved";
            } catch (SQLIntegrityConstraintViolationException e) {
                con.rollback();
                return "ERROR;This e-mail is already used";
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ON DELETE CASCADE in schema.sql also deletes the student/instructor row, registrations and grades
    private String deleteUser(int id) throws SQLException {
        if (id == userId) return "ERROR;You can't delete your own account";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) return "ERROR;User not found";
            return "OK;User deleted";
        }
    }

    // ===================================================================
    //  Admin: courses
    // ===================================================================

    // courseId = 0 -> add a new course, otherwise update that course. instructor = 0 -> no instructor
    private String saveCourse(int courseId, String name, String description, String department, String schedule,
                              String capacityText, int instructor) throws SQLException {
        if (name.isBlank() || department.isBlank()) return "ERROR;Course name and department are required";
        int capacity;
        try {
            capacity = Integer.parseInt(capacityText);
        } catch (NumberFormatException e) {
            return "ERROR;Capacity must be a number";
        }
        if (capacity <= 0) return "ERROR;Capacity must be more than 0";

        try (Connection con = DatabaseConnection.getConnection()) {
            PreparedStatement ps;
            if (courseId == 0) {
                ps = con.prepareStatement("INSERT INTO courses (course_name, description, department, schedule, "
                        + "capacity, instructor_id) VALUES (?, ?, ?, ?, ?, ?)");
            } else {
                int enrolled = queryInt(con,
                        "SELECT COUNT(*) FROM enrollments WHERE course_id = ? AND status = 'ENROLLED'", courseId);
                if (capacity < enrolled) {
                    return "ERROR;Capacity can't be less than the " + enrolled + " registered students";
                }
                ps = con.prepareStatement("UPDATE courses SET course_name = ?, description = ?, department = ?, "
                        + "schedule = ?, capacity = ?, instructor_id = ? WHERE course_id = ?");
                ps.setInt(7, courseId);
            }
            ps.setString(1, name);
            ps.setString(2, description);
            ps.setString(3, department);
            ps.setString(4, schedule);
            ps.setInt(5, capacity);
            if (instructor == 0) ps.setNull(6, Types.INTEGER);   // this is how the admin assigns an instructor
            else ps.setInt(6, instructor);
            ps.executeUpdate();
            return courseId == 0 ? "OK;Course added" : "OK;Course updated";
        } catch (SQLIntegrityConstraintViolationException e) {
            return "ERROR;That instructor does not exist";
        }
    }

    private String deleteCourse(int courseId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM courses WHERE course_id = ?")) {
            ps.setInt(1, courseId);
            if (ps.executeUpdate() == 0) return "ERROR;Course not found";
            return "OK;Course deleted";
        }
    }

    // ===================================================================
    //  Admin: reports
    // ===================================================================

    // one line per course: name;instructor;enrolled;capacity;average grade
    private String report() throws SQLException {
        String sql = "SELECT c.course_name, COALESCE(u.full_name, 'Not assigned') AS instructor, c.capacity, "
                + "  (SELECT COUNT(*) FROM enrollments e WHERE e.course_id = c.course_id AND e.status = 'ENROLLED') AS enrolled, "
                + "  (SELECT ROUND(AVG(g.grade), 1) FROM grades g JOIN enrollments e ON g.enrollment_id = e.enrollment_id "
                + "   WHERE e.course_id = c.course_id AND e.status = 'ENROLLED') AS average "
                + "FROM courses c LEFT JOIN instructors i ON c.instructor_id = i.instructor_id "
                + "LEFT JOIN users u ON i.user_id = u.user_id ORDER BY c.course_name";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            StringBuilder lines = new StringBuilder("OK;");
            while (rs.next()) {
                String average = rs.getString("average") == null ? "-" : rs.getString("average");
                lines.append("\n").append(rs.getString("course_name")).append(";").append(rs.getString("instructor"))
                     .append(";").append(rs.getInt("enrolled")).append(";").append(rs.getInt("capacity"))
                     .append(";").append(average);
            }
            return lines.toString();
        }
    }

    private String onlineUsers() {
        StringBuilder lines = new StringBuilder("OK;");
        synchronized (Server.onlineUsers) {   // lock the list while we read it
            for (String name : Server.onlineUsers) {
                lines.append("\n").append(name);
            }
        }
        return lines.toString();
    }

    // ===================================================================
    //  Small helpers
    // ===================================================================

    // runs a query that returns one number (or -1 if there is no row)
    private static int queryInt(Connection con, String sql, int... params) throws SQLException {
        PreparedStatement ps = con.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            ps.setInt(i + 1, params[i]);
        }
        ResultSet rs = ps.executeQuery();
        return rs.next() ? rs.getInt(1) : -1;
    }

    private boolean isValidEmail(String email) {
        return email.contains("@") && email.contains(".") && !email.contains(" ");
    }
}
