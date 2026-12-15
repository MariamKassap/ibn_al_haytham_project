package server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.List;

import common.Protocol;
import common.Request;
import common.Response;
import server.db.AuditDAO;
import server.db.BusinessException;
import server.db.CourseDAO;
import server.db.EnrollmentDAO;
import server.db.UserDAO;

/**
 * Talks to ONE client, on its own thread.
 * Loop: read a Request -> check login + role -> call a DAO -> send a Response.
 *
 * It also remembers who is logged in on this connection, so a client can't pretend to be someone else:
 * the student id used for REGISTER_COURSE comes from the server's memory, never from the client.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;

    // DAOs have no fields of their own, so sharing them is safe.
    private final UserDAO users = new UserDAO();
    private final CourseDAO courses = new CourseDAO();
    private final EnrollmentDAO enrollments = new EnrollmentDAO();
    private final AuditDAO audit = new AuditDAO();

    // Session state (only this thread writes it; volatile so the "connected users" list sees fresh values)
    private volatile int userId = 0;          // 0 = not logged in
    private volatile String role = "";
    private volatile String fullName = "";
    private volatile int roleId = 0;          // student_id or instructor_id

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    boolean isLoggedIn()  { return userId != 0; }
    String getRole()      { return role; }
    String getFullName()  { return fullName; }
    String getAddress()   { return socket.getRemoteSocketAddress().toString(); }

    @Override
    public void run() {
        try (socket;
             DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            while (true) {
                Request request = Request.readFrom(in);     // blocks until the client sends something
                System.out.println("[" + Thread.currentThread().getName() + "] " + who() + " -> " + request);
                Response response = process(request);
                response.writeTo(out);
            }
        } catch (EOFException | SocketException e) {
            // normal: the client closed the window or lost the connection
        } catch (IOException e) {
            System.err.println("Connection problem with " + who() + ": " + e.getMessage());
        } finally {
            ServerMain.removeClient(this);
            System.out.println("Client disconnected: " + who());
        }
    }

    /** Never throws: every problem becomes an ERROR response so the client can show it. */
    private Response process(Request r) {
        try {
            return handle(r);
        } catch (BusinessException e) {
            return Response.error(e.getMessage());
        } catch (IllegalArgumentException e) {
            return Response.error("Invalid request: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("SQL error on " + r.getCommand() + ": " + e.getMessage());
            return Response.error("Database error: " + e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            return Response.error("Server error: " + e.getMessage());
        }
    }

    private Response handle(Request r) throws SQLException, BusinessException {
        String cmd = r.getCommand();

        if (cmd.equals(Protocol.LOGIN)) return login(r);
        if (!isLoggedIn()) return Response.error("Please log in first");

        switch (cmd) {
            // ---------------- everyone ----------------
            case Protocol.LOGOUT -> {
                System.out.println(fullName + " logged out");
                userId = 0; role = ""; fullName = ""; roleId = 0;
                return Response.ok("Logged out");
            }
            case Protocol.GET_PROFILE -> {
                return Response.ok("", users.getProfile(userId));
            }
            case Protocol.UPDATE_PROFILE -> {
                users.updateEmail(userId, r.arg(0));
                return Response.ok("Profile updated");
            }
            case Protocol.CHANGE_PASSWORD -> {
                users.changePassword(userId, r.arg(0), r.arg(1));
                return Response.ok("Password changed");
            }
            case Protocol.GET_COURSES -> {
                return Response.ok("", courses.search(r.argCount() > 0 ? r.arg(0) : ""));
            }
            case Protocol.COURSE_DETAILS -> {
                return Response.ok("", List.<String[]>of(courses.details(r.intArg(0))));
            }

            // ---------------- student ----------------
            case Protocol.REGISTER_COURSE -> {
                requireRole("STUDENT");
                enrollments.register(roleId, r.intArg(0));
                return Response.ok("Registered successfully");
            }
            case Protocol.DROP_COURSE -> {
                requireRole("STUDENT");
                enrollments.drop(roleId, r.intArg(0));
                return Response.ok("Course dropped");
            }
            case Protocol.MY_COURSES -> {
                requireRole("STUDENT");
                return Response.ok("", enrollments.myCourses(roleId));
            }
            case Protocol.VIEW_GRADES -> {
                requireRole("STUDENT");
                return Response.ok("", enrollments.grades(roleId));
            }

            // ---------------- instructor ----------------
            case Protocol.TEACHING_COURSES -> {
                requireRole("INSTRUCTOR");
                return Response.ok("", courses.teachingCourses(roleId));
            }
            case Protocol.CLASS_LIST -> {
                requireRole("INSTRUCTOR", "ADMIN");
                Integer owner = role.equals("ADMIN") ? null : roleId;
                return Response.ok("", enrollments.classList(r.intArg(0), owner));
            }
            case Protocol.UPDATE_GRADE -> {
                requireRole("INSTRUCTOR");
                enrollments.updateGrade(roleId, r.intArg(0), r.arg(1), r.arg(2));
                return Response.ok("Grade saved");
            }

            // ---------------- admin ----------------
            case Protocol.LIST_USERS -> {
                requireRole("ADMIN");
                return Response.ok("", users.listUsers(r.arg(0)));
            }
            case Protocol.LIST_INSTRUCTORS -> {
                requireRole("ADMIN");
                return Response.ok("", users.listInstructors());
            }
            case Protocol.ADD_USER -> {
                requireRole("ADMIN");
                int id = users.addUser(r.arg(0), r.arg(1), r.arg(2), r.arg(3), r.arg(4), r.arg(5), r.arg(6));
                audit.log(userId, "Added " + r.arg(4) + " '" + r.arg(0) + "' (user #" + id + ")");
                return Response.ok("User created");
            }
            case Protocol.UPDATE_USER -> {
                requireRole("ADMIN");
                users.updateUser(r.intArg(0), r.arg(1), r.arg(2), r.arg(3), r.arg(4), r.arg(5));
                audit.log(userId, "Updated user #" + r.arg(0));
                return Response.ok("User updated");
            }
            case Protocol.DELETE_USER -> {
                requireRole("ADMIN");
                if (r.intArg(0) == userId) return Response.error("You can't delete your own account");
                users.deleteUser(r.intArg(0));
                audit.log(userId, "Deleted user #" + r.arg(0));
                return Response.ok("User deleted");
            }
            case Protocol.ADD_COURSE -> {
                requireRole("ADMIN");
                int id = courses.add(r.arg(0), r.arg(1), r.arg(2), r.arg(3), r.arg(4), r.arg(5));
                audit.log(userId, "Added course '" + r.arg(0) + "' (#" + id + ")");
                return Response.ok("Course created");
            }
            case Protocol.UPDATE_COURSE -> {
                requireRole("ADMIN");
                courses.update(r.intArg(0), r.arg(1), r.arg(2), r.arg(3), r.arg(4), r.arg(5), r.arg(6));
                audit.log(userId, "Updated course #" + r.arg(0));
                return Response.ok("Course updated");
            }
            case Protocol.DELETE_COURSE -> {
                requireRole("ADMIN");
                courses.delete(r.intArg(0));
                audit.log(userId, "Deleted course #" + r.arg(0));
                return Response.ok("Course deleted");
            }
            case Protocol.ASSIGN_INSTRUCTOR -> {
                requireRole("ADMIN");
                courses.assignInstructor(r.intArg(0), r.arg(1));
                audit.log(userId, "Assigned instructor #" + r.arg(1) + " to course #" + r.arg(0));
                return Response.ok("Instructor assigned");
            }
            case Protocol.REPORT_SUMMARY -> {
                requireRole("ADMIN");
                return Response.ok("", courses.reportSummary());
            }
            case Protocol.CONNECTED_USERS -> {
                requireRole("ADMIN");
                return Response.ok("", ServerMain.connectedUsers());
            }
            case Protocol.AUDIT_LOG -> {
                requireRole("ADMIN");
                return Response.ok("", audit.latest());
            }
            default -> {
                return Response.error("Unknown command: " + cmd);
            }
        }
    }

    private Response login(Request r) throws SQLException, BusinessException {
        String username = r.arg(0).trim();
        String password = r.arg(1);
        if (username.isEmpty() || password.isEmpty()) throw new BusinessException("Username and password are required");

        String[] row = users.login(username, password);   // [user_id, role, full_name, role_id]
        userId = Integer.parseInt(row[0]);
        role = row[1];
        fullName = row[2];
        roleId = Integer.parseInt(row[3]);
        System.out.println(fullName + " logged in as " + role);
        return Response.ok("Welcome " + fullName, List.<String[]>of(row));
    }

    /** Stops e.g. a student from sending ADD_COURSE with a hand-made client. */
    private void requireRole(String... allowed) throws BusinessException {
        for (String a : allowed) if (a.equals(role)) return;
        throw new BusinessException("You are not allowed to do this");
    }

    private String who() {
        return isLoggedIn() ? fullName + " (" + role + ")" : socket.getRemoteSocketAddress().toString();
    }
}
