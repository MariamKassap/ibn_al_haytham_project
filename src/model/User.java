package model;

// A user of the system (student, instructor or admin).
// Student and Instructor extend this class and add their own fields.
public class User {
    protected int userId;
    protected String username;
    protected String fullName;
    protected String email;
    protected String role;   // STUDENT, INSTRUCTOR or ADMIN

    public User(int userId, String username, String fullName, String email, String role) {
        this.userId = userId;
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
    }

    public int getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getRole() { return role; }

    // To send an object over the socket we turn it into one line of text,
    // fields separated by ";"   example: 4;ahmed;Ahmed Ali;ahmed@uni.edu;STUDENT
    public String toLine() {
        return userId + ";" + username + ";" + fullName + ";" + email + ";" + role;
    }

    // The opposite of toLine(): build the object back from the line
    public static User fromLine(String line) {
        String[] p = line.split(";", -1);
        return new User(Integer.parseInt(p[0]), p[1], p[2], p[3], p[4]);
    }

    @Override
    public String toString() {
        return fullName;
    }
}
