package model;

// One student registered in one course (+ the grade if there is one)
public class Enrollment {
    private int enrollmentId;
    private String studentName;
    private String courseName;
    private String instructorName;
    private String schedule;
    private String date;
    private String grade;      // "" = not graded yet
    private String remarks;
    private int courseId;

    public Enrollment(int enrollmentId, int courseId, String studentName, String courseName, String instructorName,
                      String schedule, String date, String grade, String remarks) {
        this.enrollmentId = enrollmentId;
        this.courseId = courseId;
        this.studentName = studentName;
        this.courseName = courseName;
        this.instructorName = instructorName;
        this.schedule = schedule;
        this.date = date;
        this.grade = grade;
        this.remarks = remarks;
    }

    public int getEnrollmentId() { return enrollmentId; }
    public int getCourseId() { return courseId; }
    public String getStudentName() { return studentName; }
    public String getCourseName() { return courseName; }
    public String getInstructorName() { return instructorName; }
    public String getSchedule() { return schedule; }
    public String getDate() { return date; }
    public String getGrade() { return grade; }
    public String getRemarks() { return remarks; }

    public String getLetter() {
        if (grade.isEmpty()) return "Pending";
        double g = Double.parseDouble(grade);
        if (g >= 90) return "A";
        if (g >= 80) return "B";
        if (g >= 70) return "C";
        if (g >= 60) return "D";
        return "F";
    }

    public String toLine() {
        return enrollmentId + ";" + courseId + ";" + studentName + ";" + courseName + ";" + instructorName + ";"
                + schedule + ";" + date + ";" + grade + ";" + remarks;
    }

    public static Enrollment fromLine(String line) {
        String[] p = line.split(";", -1);
        return new Enrollment(Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2], p[3], p[4], p[5], p[6], p[7], p[8]);
    }
}
