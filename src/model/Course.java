package model;

public class Course {
    private int courseId;
    private String courseName;
    private String description;
    private String department;
    private String schedule;
    private int capacity;
    private int enrolled;          // how many students registered now
    private int instructorId;      // 0 = no instructor yet
    private String instructorName;

    public Course(int courseId, String courseName, String description, String department, String schedule,
                  int capacity, int enrolled, int instructorId, String instructorName) {
        this.courseId = courseId;
        this.courseName = courseName;
        this.description = description;
        this.department = department;
        this.schedule = schedule;
        this.capacity = capacity;
        this.enrolled = enrolled;
        this.instructorId = instructorId;
        this.instructorName = instructorName;
    }

    public int getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getDescription() { return description; }
    public String getDepartment() { return department; }
    public String getSchedule() { return schedule; }
    public int getCapacity() { return capacity; }
    public int getEnrolled() { return enrolled; }
    public int getInstructorId() { return instructorId; }
    public String getInstructorName() { return instructorName; }

    public int getSeatsLeft() {
        return capacity - enrolled;
    }

    public String toLine() {
        return courseId + ";" + courseName + ";" + description + ";" + department + ";" + schedule + ";"
                + capacity + ";" + enrolled + ";" + instructorId + ";" + instructorName;
    }

    public static Course fromLine(String line) {
        String[] p = line.split(";", -1);
        return new Course(Integer.parseInt(p[0]), p[1], p[2], p[3], p[4],
                Integer.parseInt(p[5]), Integer.parseInt(p[6]), Integer.parseInt(p[7]), p[8]);
    }

    @Override
    public String toString() {
        return courseName;   // what a ComboBox shows
    }
}
