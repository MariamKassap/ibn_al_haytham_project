package model;

public class Student extends User {
    private int studentId;
    private String department;
    private int academicYear;

    public Student(int userId, String username, String fullName, String email,
                   int studentId, String department, int academicYear) {
        super(userId, username, fullName, email, "STUDENT");
        this.studentId = studentId;
        this.department = department;
        this.academicYear = academicYear;
    }

    public int getStudentId() { return studentId; }
    public String getDepartment() { return department; }
    public int getAcademicYear() { return academicYear; }

    // userId;username;fullName;email;studentId;department;academicYear
    @Override
    public String toLine() {
        return userId + ";" + username + ";" + fullName + ";" + email + ";"
                + studentId + ";" + department + ";" + academicYear;
    }

    public static Student fromLine(String line) {
        String[] p = line.split(";", -1);
        return new Student(Integer.parseInt(p[0]), p[1], p[2], p[3],
                Integer.parseInt(p[4]), p[5], Integer.parseInt(p[6]));
    }
}
