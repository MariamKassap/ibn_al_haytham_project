package model;

public class Instructor extends User {
    private int instructorId;
    private String department;

    public Instructor(int userId, String username, String fullName, String email,
                      int instructorId, String department) {
        super(userId, username, fullName, email, "INSTRUCTOR");
        this.instructorId = instructorId;
        this.department = department;
    }

    public int getInstructorId() { return instructorId; }
    public String getDepartment() { return department; }

    // userId;username;fullName;email;instructorId;department
    @Override
    public String toLine() {
        return userId + ";" + username + ";" + fullName + ";" + email + ";" + instructorId + ";" + department;
    }

    public static Instructor fromLine(String line) {
        String[] p = line.split(";", -1);
        return new Instructor(Integer.parseInt(p[0]), p[1], p[2], p[3], Integer.parseInt(p[4]), p[5]);
    }
}
