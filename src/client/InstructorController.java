package client;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import model.Course;
import model.Enrollment;
import model.User;

// Instructor dashboard: choose one of my courses -> see its students -> enter grades
public class InstructorController {
    private Stage stage;
    private User user;

    private ComboBox<Course> coursesBox = new ComboBox<>();
    private Label infoLabel = new Label("Choose a course to see its students");
    private TableView<Enrollment> studentsTable = new TableView<>();
    private TextField gradeField = new TextField();
    private TextField remarksField = new TextField();

    public InstructorController(Stage stage, User user) {
        this.stage = stage;
        this.user = user;
    }

    public void show() {
        UIHelper.addColumn(studentsTable, "Student", "studentName");
        UIHelper.addColumn(studentsTable, "Registered On", "date");
        UIHelper.addColumn(studentsTable, "Grade", "grade");
        UIHelper.addColumn(studentsTable, "Letter", "letter");
        UIHelper.addColumn(studentsTable, "Remarks", "remarks");

        coursesBox.setPromptText("My courses");
        coursesBox.setOnAction(e -> loadStudents());

        // when a student is selected, show his current grade in the fields
        studentsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldRow, row) -> {
            if (row != null) {
                gradeField.setText(row.getGrade());
                remarksField.setText(row.getRemarks());
            }
        });

        gradeField.setPromptText("Grade (0 - 100)");
        remarksField.setPromptText("Remarks");
        Button saveButton = new Button("Save Grade");
        saveButton.setOnAction(e -> saveGrade());

        VBox content = new VBox(10,
                new HBox(10, new Label("Course:"), coursesBox),
                infoLabel,
                studentsTable,
                new HBox(10, new Label("Grade:"), gradeField, new Label("Remarks:"), remarksField, saveButton));
        content.setPadding(new Insets(10));

        BorderPane root = new BorderPane(content);
        root.setTop(UIHelper.topBar(stage, user.getFullName(), "Instructor"));

        stage.setTitle("Smart University - Instructor");
        stage.setScene(new Scene(root, 950, 600));

        loadMyCourses();
    }

    private void loadMyCourses() {
        ClientConnection.sendInBackground("MY_TEACHING_COURSES", reply -> {
            coursesBox.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                coursesBox.getItems().add(Course.fromLine(line));
            }
        });
    }

    private void loadStudents() {
        Course course = coursesBox.getValue();
        if (course == null) return;

        ClientConnection.sendInBackground("CLASS_LIST;" + course.getCourseId(), reply -> {
            if (!ClientConnection.isOk(reply)) {
                UIHelper.showReply(reply);
                return;
            }
            studentsTable.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                studentsTable.getItems().add(Enrollment.fromLine(line));
            }
            infoLabel.setText(course.getCourseName() + "  |  " + course.getSchedule() + "  |  "
                    + studentsTable.getItems().size() + " students of " + course.getCapacity() + " seats");
        });
    }

    private void saveGrade() {
        Enrollment student = studentsTable.getSelectionModel().getSelectedItem();
        if (student == null) {
            UIHelper.showError("Please select a student first");
            return;
        }

        // check the grade here first (the server checks again)
        double grade;
        try {
            grade = Double.parseDouble(gradeField.getText().trim());
        } catch (NumberFormatException ex) {
            UIHelper.showError("Grade must be a number");
            return;
        }
        if (grade < 0 || grade > 100) {
            UIHelper.showError("Grade must be between 0 and 100");
            return;
        }

        String request = ClientConnection.makeRequest("UPDATE_GRADE",
                String.valueOf(student.getEnrollmentId()), gradeField.getText(), remarksField.getText());
        ClientConnection.sendInBackground(request, reply -> {
            UIHelper.showReply(reply);
            loadStudents();
        });
    }
}
