package client;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import model.Course;
import model.Enrollment;
import model.Student;
import model.User;

// Student dashboard: browse/register courses, my courses (drop), grades, profile
public class StudentController {
    private Stage stage;
    private User user;

    private TableView<Course> coursesTable = new TableView<>();
    private TableView<Enrollment> myCoursesTable = new TableView<>();
    private TableView<Enrollment> gradesTable = new TableView<>();
    private TextField searchField = new TextField();
    private Label averageLabel = new Label();

    // profile fields
    private Label usernameLabel = new Label();
    private Label nameLabel = new Label();
    private Label departmentLabel = new Label();
    private Label yearLabel = new Label();
    private TextField emailField = new TextField();
    private PasswordField oldPasswordField = new PasswordField();
    private PasswordField newPasswordField = new PasswordField();

    public StudentController(Stage stage, User user) {
        this.stage = stage;
        this.user = user;
    }

    public void show() {
        TabPane tabs = new TabPane(coursesTab(), myCoursesTab(), gradesTab(), profileTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        BorderPane root = new BorderPane(tabs);
        root.setTop(UIHelper.topBar(stage, user.getFullName(), "Student"));

        stage.setTitle("Smart University - Student");
        stage.setScene(new Scene(root, 950, 600));

        loadCourses();
        loadMyCourses();
    }

    // ---------------- Tab 1: all courses ----------------
    private Tab coursesTab() {
        UIHelper.addColumn(coursesTable, "Course", "courseName");
        UIHelper.addColumn(coursesTable, "Department", "department");
        UIHelper.addColumn(coursesTable, "Instructor", "instructorName");
        UIHelper.addColumn(coursesTable, "Schedule", "schedule");
        UIHelper.addColumn(coursesTable, "Capacity", "capacity");
        UIHelper.addColumn(coursesTable, "Seats Left", "seatsLeft");

        searchField.setPromptText("Search by course, department or instructor...");
        searchField.textProperty().addListener((obs, oldText, newText) -> loadCourses());   // live search

        Button detailsButton = new Button("Details");
        detailsButton.setOnAction(e -> showDetails());

        Button registerButton = new Button("Register");
        registerButton.setOnAction(e -> register());

        VBox box = new VBox(10, searchField, coursesTable, new HBox(10, detailsButton, registerButton));
        box.setPadding(new Insets(10));
        return new Tab("Courses", box);
    }

    private void loadCourses() {
        String request = ClientConnection.makeRequest("GET_COURSES", searchField.getText());
        ClientConnection.sendInBackground(request, reply -> {
            coursesTable.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                coursesTable.getItems().add(Course.fromLine(line));
            }
        });
    }

    private void showDetails() {
        Course c = coursesTable.getSelectionModel().getSelectedItem();
        if (c == null) {
            UIHelper.showError("Please select a course first");
            return;
        }
        UIHelper.showMessage(Alert.AlertType.INFORMATION,
                "Course: " + c.getCourseName()
                + "\nDepartment: " + c.getDepartment()
                + "\nInstructor: " + c.getInstructorName()
                + "\nSchedule: " + c.getSchedule()
                + "\nAvailable seats: " + c.getSeatsLeft() + " of " + c.getCapacity()
                + "\n\n" + c.getDescription());
    }

    private void register() {
        Course c = coursesTable.getSelectionModel().getSelectedItem();
        if (c == null) {
            UIHelper.showError("Please select a course first");
            return;
        }
        if (!UIHelper.confirm("Register in " + c.getCourseName() + "?")) return;

        ClientConnection.sendInBackground("REGISTER_COURSE;" + c.getCourseId(), reply -> {
            UIHelper.showReply(reply);   // "Registered successfully" or the reason it failed
            loadCourses();
            loadMyCourses();
        });
    }

    // ---------------- Tab 2: my courses ----------------
    private Tab myCoursesTab() {
        UIHelper.addColumn(myCoursesTable, "Course", "courseName");
        UIHelper.addColumn(myCoursesTable, "Instructor", "instructorName");
        UIHelper.addColumn(myCoursesTable, "Schedule", "schedule");
        UIHelper.addColumn(myCoursesTable, "Registered On", "date");

        Button dropButton = new Button("Drop Course");
        dropButton.setOnAction(e -> drop());

        VBox box = new VBox(10, myCoursesTable, dropButton);
        box.setPadding(new Insets(10));
        return new Tab("My Courses", box);
    }

    private void loadMyCourses() {
        ClientConnection.sendInBackground("MY_COURSES", reply -> {
            myCoursesTable.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                myCoursesTable.getItems().add(Enrollment.fromLine(line));
            }
        });
    }

    private void drop() {
        Enrollment e = myCoursesTable.getSelectionModel().getSelectedItem();
        if (e == null) {
            UIHelper.showError("Please select a course first");
            return;
        }
        if (!UIHelper.confirm("Drop " + e.getCourseName() + "?")) return;

        ClientConnection.sendInBackground("DROP_COURSE;" + e.getCourseId(), reply -> {
            UIHelper.showReply(reply);
            loadCourses();
            loadMyCourses();
        });
    }

    // ---------------- Tab 3: grades ----------------
    private Tab gradesTab() {
        UIHelper.addColumn(gradesTable, "Course", "courseName");
        UIHelper.addColumn(gradesTable, "Grade", "grade");
        UIHelper.addColumn(gradesTable, "Letter", "letter");
        UIHelper.addColumn(gradesTable, "Remarks", "remarks");

        averageLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        VBox box = new VBox(10, gradesTable, averageLabel);
        box.setPadding(new Insets(10));

        Tab tab = new Tab("Grades", box);
        tab.setOnSelectionChanged(e -> {
            if (tab.isSelected()) loadGrades();   // reload every time the tab is opened
        });
        return tab;
    }

    private void loadGrades() {
        ClientConnection.sendInBackground("VIEW_GRADES", reply -> {
            gradesTable.getItems().clear();
            double total = 0;
            int count = 0;
            for (String line : ClientConnection.getLines(reply)) {
                Enrollment e = Enrollment.fromLine(line);
                gradesTable.getItems().add(e);
                if (!e.getGrade().isEmpty()) {
                    total += Double.parseDouble(e.getGrade());
                    count++;
                }
            }
            if (count == 0) averageLabel.setText("No grades yet");
            else averageLabel.setText(String.format("Average: %.2f", total / count));
        });
    }

    // ---------------- Tab 4: profile ----------------
    private Tab profileTab() {
        Button saveEmailButton = new Button("Save E-mail");
        saveEmailButton.setOnAction(e -> {
            String request = ClientConnection.makeRequest("UPDATE_PROFILE", emailField.getText());
            ClientConnection.sendInBackground(request, UIHelper::showReply);
        });

        Button changePasswordButton = new Button("Change Password");
        changePasswordButton.setOnAction(e -> {
            if (newPasswordField.getText().length() < 4) {
                UIHelper.showError("New password must be at least 4 characters");
                return;
            }
            String request = ClientConnection.makeRequest("CHANGE_PASSWORD",
                    oldPasswordField.getText(), newPasswordField.getText());
            ClientConnection.sendInBackground(request, reply -> {
                UIHelper.showReply(reply);
                oldPasswordField.clear();
                newPasswordField.clear();
            });
        });

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.setPadding(new Insets(15));
        form.addRow(0, new Label("Username:"), usernameLabel);
        form.addRow(1, new Label("Full name:"), nameLabel);
        form.addRow(2, new Label("Department:"), departmentLabel);
        form.addRow(3, new Label("Academic year:"), yearLabel);
        form.addRow(4, new Label("E-mail:"), emailField, saveEmailButton);
        form.addRow(5, new Label("Current password:"), oldPasswordField);
        form.addRow(6, new Label("New password:"), newPasswordField, changePasswordButton);

        Tab tab = new Tab("Profile", form);
        tab.setOnSelectionChanged(e -> {
            if (tab.isSelected()) loadProfile();
        });
        return tab;
    }

    private void loadProfile() {
        ClientConnection.sendInBackground("GET_PROFILE", reply -> {
            if (!ClientConnection.isOk(reply)) {
                UIHelper.showReply(reply);
                return;
            }
            Student s = Student.fromLine(ClientConnection.getLines(reply).get(0));
            usernameLabel.setText(s.getUsername());
            nameLabel.setText(s.getFullName());
            departmentLabel.setText(s.getDepartment());
            yearLabel.setText(String.valueOf(s.getAcademicYear()));
            emailField.setText(s.getEmail());
        });
    }
}
