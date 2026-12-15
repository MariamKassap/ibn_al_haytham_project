package client;

import common.Protocol;
import common.Request;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Instructor dashboard: assigned courses -> class list -> grade entry. */
public class InstructorView {
    // [course_id, course_name, schedule, capacity, enrolled]
    private final TableView<String[]> coursesTable = UI.table("", "Course", "Schedule", "Capacity", "Enrolled");
    // [enrollment_id, student_id, full_name, department, academic_year, grade, remarks]
    private final TableView<String[]> classTable =
            UI.table("", "Student ID", "Name", "Department", "Year", "Grade", "Remarks");

    private final Label classTitle = ProfileTab.title("Select a course to see its students");
    private final Label studentLabel = new Label("-");
    private final TextField gradeField = new TextField();
    private final TextField remarksField = new TextField();

    public TabPane getTabs() {
        TabPane tabs = new TabPane(coursesTab(), new ProfileTab().build());
        loadCourses();
        return tabs;
    }

    private Tab coursesTab() {
        // when a course is selected -> load its class list
        coursesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, course) -> {
            if (course != null) loadClass(course);
        });
        // when a student is selected -> put the current grade in the form
        classTable.getSelectionModel().selectedItemProperty().addListener((obs, o, s) -> {
            studentLabel.setText(s == null ? "-" : s[2]);
            gradeField.setText(s == null ? "" : s[5]);
            remarksField.setText(s == null ? "" : s[6]);
        });

        gradeField.setPromptText("0 - 100");
        Button save = new Button("Save grade");
        save.setStyle("-fx-base: #2e7d32;");
        save.setOnAction(e -> saveGrade());

        VBox left = new VBox(10, ProfileTab.title("My Courses"), coursesTable);
        VBox.setVgrow(coursesTable, Priority.ALWAYS);

        VBox gradeBox = new VBox(5, ProfileTab.title("Grade entry"),
                UI.form("Student:", studentLabel, "Grade:", gradeField, "Remarks:", remarksField), save);
        VBox right = new VBox(10, classTitle, classTable, gradeBox);
        VBox.setVgrow(classTable, Priority.ALWAYS);

        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.35);
        split.setStyle("-fx-padding: 10;");
        return new Tab("Courses & Grades", split);
    }

    private void loadCourses() {
        Async.call(new Request(Protocol.TEACHING_COURSES), r -> UI.fill(coursesTable, r.getRows()));
    }

    private void loadClass(String[] course) {
        Async.call(new Request(Protocol.CLASS_LIST, course[0]), r -> {
            classTitle.setText(course[1] + " — " + r.getRows().size() + " students (capacity " + course[3] + ")");
            UI.fill(classTable, r.getRows());
        });
    }

    private void saveGrade() {
        String[] student = UI.selected(classTable, "a student");
        if (student == null) return;
        String g = gradeField.getText().trim();
        try {
            double value = Double.parseDouble(g);
            if (value < 0 || value > 100) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            UI.error("Grade must be a number from 0 to 100.");
            return;
        }
        Async.call(new Request(Protocol.UPDATE_GRADE, student[0], g, remarksField.getText().trim()), r -> {
            UI.info(r.getMessage() + " for " + student[2]);
            String[] course = coursesTable.getSelectionModel().getSelectedItem();
            if (course != null) loadClass(course);
        });
    }
}
