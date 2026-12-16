package client;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import model.Course;
import model.Instructor;
import model.Student;
import model.User;

// Admin dashboard: manage students, instructors and courses + reports.
// Every tab = a table on top + a form under it. Click a row to fill the form.
public class AdminController {
    private Stage stage;
    private User user;

    // students tab
    private TableView<Student> studentsTable = new TableView<>();
    private TextField sUsername = new TextField();
    private PasswordField sPassword = new PasswordField();
    private TextField sName = new TextField();
    private TextField sEmail = new TextField();
    private TextField sDepartment = new TextField();
    private ComboBox<Integer> sYear = new ComboBox<>();

    // instructors tab
    private TableView<Instructor> instructorsTable = new TableView<>();
    private TextField iUsername = new TextField();
    private PasswordField iPassword = new PasswordField();
    private TextField iName = new TextField();
    private TextField iEmail = new TextField();
    private TextField iDepartment = new TextField();

    // courses tab
    private TableView<Course> coursesTable = new TableView<>();
    private TextField cName = new TextField();
    private TextField cDescription = new TextField();
    private TextField cDepartment = new TextField();
    private TextField cSchedule = new TextField();
    private TextField cCapacity = new TextField();
    private ComboBox<Instructor> cInstructor = new ComboBox<>();

    // reports tab
    private TextArea reportArea = new TextArea();
    private List<String> reportLines = new ArrayList<>();

    public AdminController(Stage stage, User user) {
        this.stage = stage;
        this.user = user;
    }

    public void show() {
        TabPane tabs = new TabPane(studentsTab(), instructorsTab(), coursesTab(), reportsTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        BorderPane root = new BorderPane(tabs);
        root.setTop(UIHelper.topBar(stage, user.getFullName(), "Admin"));

        stage.setTitle("Smart University - Admin");
        stage.setScene(new Scene(root, 950, 600));

        loadStudents();
        loadInstructors();
        loadCourses();
    }

    // a simple 2-column form: label, field, label, field...
    private GridPane makeForm(Object... labelsAndFields) {
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(8);
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            int row = (i / 2) / 2;
            int col = ((i / 2) % 2) * 2;
            form.add(new Label((String) labelsAndFields[i]), col, row);
            form.add((javafx.scene.Node) labelsAndFields[i + 1], col + 1, row);
        }
        return form;
    }

    // ===================================================================
    //  Students
    // ===================================================================
    private Tab studentsTab() {
        UIHelper.addColumn(studentsTable, "Username", "username");
        UIHelper.addColumn(studentsTable, "Full Name", "fullName");
        UIHelper.addColumn(studentsTable, "E-mail", "email");
        UIHelper.addColumn(studentsTable, "Department", "department");
        UIHelper.addColumn(studentsTable, "Year", "academicYear");

        sYear.getItems().addAll(1, 2, 3, 4, 5);
        sYear.setValue(1);
        sPassword.setPromptText("empty = keep old password");

        // click a row -> fill the form
        studentsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldRow, s) -> {
            if (s == null) return;
            sUsername.setText(s.getUsername());
            sUsername.setDisable(true);   // username can't be changed
            sName.setText(s.getFullName());
            sEmail.setText(s.getEmail());
            sDepartment.setText(s.getDepartment());
            sYear.setValue(s.getAcademicYear());
            sPassword.clear();
        });

        Button add = new Button("Add");
        add.setOnAction(e -> {
            String request = ClientConnection.makeRequest("ADD_STUDENT", sUsername.getText(), sPassword.getText(),
                    sName.getText(), sEmail.getText(), sDepartment.getText(), String.valueOf(sYear.getValue()));
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "students"));
        });

        Button update = new Button("Update");
        update.setOnAction(e -> {
            Student s = studentsTable.getSelectionModel().getSelectedItem();
            if (s == null) { UIHelper.showError("Please select a student first"); return; }
            String request = ClientConnection.makeRequest("UPDATE_STUDENT", String.valueOf(s.getUserId()),
                    sName.getText(), sEmail.getText(), sDepartment.getText(), String.valueOf(sYear.getValue()),
                    sPassword.getText());
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "students"));
        });

        Button delete = new Button("Delete");
        delete.setOnAction(e -> {
            Student s = studentsTable.getSelectionModel().getSelectedItem();
            if (s == null) { UIHelper.showError("Please select a student first"); return; }
            if (!UIHelper.confirm("Delete " + s.getFullName() + "? Their registrations and grades will be deleted too.")) return;
            ClientConnection.sendInBackground("DELETE_USER;" + s.getUserId(), reply -> afterSave(reply, "students"));
        });

        Button clear = new Button("Clear");
        clear.setOnAction(e -> clearStudentForm());

        GridPane form = makeForm("Username:", sUsername, "Password:", sPassword, "Full name:", sName,
                "E-mail:", sEmail, "Department:", sDepartment, "Year:", sYear);

        VBox box = new VBox(10, studentsTable, form, new HBox(10, add, update, delete, clear));
        box.setPadding(new Insets(10));
        return new Tab("Students", box);
    }

    private void loadStudents() {
        ClientConnection.sendInBackground("GET_STUDENTS", reply -> {
            studentsTable.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                studentsTable.getItems().add(Student.fromLine(line));
            }
        });
    }

    private void clearStudentForm() {
        studentsTable.getSelectionModel().clearSelection();
        sUsername.clear();
        sUsername.setDisable(false);
        sPassword.clear();
        sName.clear();
        sEmail.clear();
        sDepartment.clear();
        sYear.setValue(1);
    }

    // ===================================================================
    //  Instructors
    // ===================================================================
    private Tab instructorsTab() {
        UIHelper.addColumn(instructorsTable, "Username", "username");
        UIHelper.addColumn(instructorsTable, "Full Name", "fullName");
        UIHelper.addColumn(instructorsTable, "E-mail", "email");
        UIHelper.addColumn(instructorsTable, "Department", "department");

        iPassword.setPromptText("empty = keep old password");

        instructorsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldRow, ins) -> {
            if (ins == null) return;
            iUsername.setText(ins.getUsername());
            iUsername.setDisable(true);
            iName.setText(ins.getFullName());
            iEmail.setText(ins.getEmail());
            iDepartment.setText(ins.getDepartment());
            iPassword.clear();
        });

        Button add = new Button("Add");
        add.setOnAction(e -> {
            String request = ClientConnection.makeRequest("ADD_INSTRUCTOR", iUsername.getText(), iPassword.getText(),
                    iName.getText(), iEmail.getText(), iDepartment.getText());
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "instructors"));
        });

        Button update = new Button("Update");
        update.setOnAction(e -> {
            Instructor ins = instructorsTable.getSelectionModel().getSelectedItem();
            if (ins == null) { UIHelper.showError("Please select an instructor first"); return; }
            String request = ClientConnection.makeRequest("UPDATE_INSTRUCTOR", String.valueOf(ins.getUserId()),
                    iName.getText(), iEmail.getText(), iDepartment.getText(), iPassword.getText());
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "instructors"));
        });

        Button delete = new Button("Delete");
        delete.setOnAction(e -> {
            Instructor ins = instructorsTable.getSelectionModel().getSelectedItem();
            if (ins == null) { UIHelper.showError("Please select an instructor first"); return; }
            if (!UIHelper.confirm("Delete " + ins.getFullName() + "? Their courses will have no instructor.")) return;
            ClientConnection.sendInBackground("DELETE_USER;" + ins.getUserId(), reply -> afterSave(reply, "instructors"));
        });

        Button clear = new Button("Clear");
        clear.setOnAction(e -> clearInstructorForm());

        GridPane form = makeForm("Username:", iUsername, "Password:", iPassword, "Full name:", iName,
                "E-mail:", iEmail, "Department:", iDepartment);

        VBox box = new VBox(10, instructorsTable, form, new HBox(10, add, update, delete, clear));
        box.setPadding(new Insets(10));
        return new Tab("Instructors", box);
    }

    private void loadInstructors() {
        ClientConnection.sendInBackground("GET_INSTRUCTORS", reply -> {
            instructorsTable.getItems().clear();
            cInstructor.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                Instructor ins = Instructor.fromLine(line);
                instructorsTable.getItems().add(ins);
                cInstructor.getItems().add(ins);   // also used in the course form
            }
        });
    }

    private void clearInstructorForm() {
        instructorsTable.getSelectionModel().clearSelection();
        iUsername.clear();
        iUsername.setDisable(false);
        iPassword.clear();
        iName.clear();
        iEmail.clear();
        iDepartment.clear();
    }

    // ===================================================================
    //  Courses
    // ===================================================================
    private Tab coursesTab() {
        UIHelper.addColumn(coursesTable, "ID", "courseId");
        UIHelper.addColumn(coursesTable, "Course", "courseName");
        UIHelper.addColumn(coursesTable, "Department", "department");
        UIHelper.addColumn(coursesTable, "Instructor", "instructorName");
        UIHelper.addColumn(coursesTable, "Schedule", "schedule");
        UIHelper.addColumn(coursesTable, "Capacity", "capacity");
        UIHelper.addColumn(coursesTable, "Registered", "enrolled");

        cSchedule.setPromptText("e.g. Sun/Tue 10:00-11:30");
        cInstructor.setPromptText("No instructor");

        coursesTable.getSelectionModel().selectedItemProperty().addListener((obs, oldRow, c) -> {
            if (c == null) return;
            cName.setText(c.getCourseName());
            cDescription.setText(c.getDescription());
            cDepartment.setText(c.getDepartment());
            cSchedule.setText(c.getSchedule());
            cCapacity.setText(String.valueOf(c.getCapacity()));
            cInstructor.setValue(null);
            for (Instructor ins : cInstructor.getItems()) {
                if (ins.getInstructorId() == c.getInstructorId()) cInstructor.setValue(ins);
            }
        });

        Button add = new Button("Add");
        add.setOnAction(e -> {
            String request = ClientConnection.makeRequest("ADD_COURSE", cName.getText(), cDescription.getText(),
                    cDepartment.getText(), cSchedule.getText(), cCapacity.getText(), selectedInstructorId());
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "courses"));
        });

        Button update = new Button("Update");
        update.setOnAction(e -> {
            Course c = coursesTable.getSelectionModel().getSelectedItem();
            if (c == null) { UIHelper.showError("Please select a course first"); return; }
            String request = ClientConnection.makeRequest("UPDATE_COURSE", String.valueOf(c.getCourseId()),
                    cName.getText(), cDescription.getText(), cDepartment.getText(), cSchedule.getText(),
                    cCapacity.getText(), selectedInstructorId());
            ClientConnection.sendInBackground(request, reply -> afterSave(reply, "courses"));
        });

        Button delete = new Button("Delete");
        delete.setOnAction(e -> {
            Course c = coursesTable.getSelectionModel().getSelectedItem();
            if (c == null) { UIHelper.showError("Please select a course first"); return; }
            if (!UIHelper.confirm("Delete " + c.getCourseName() + "? All its registrations will be deleted.")) return;
            ClientConnection.sendInBackground("DELETE_COURSE;" + c.getCourseId(), reply -> afterSave(reply, "courses"));
        });

        Button clear = new Button("Clear");
        clear.setOnAction(e -> clearCourseForm());

        GridPane form = makeForm("Name:", cName, "Department:", cDepartment, "Description:", cDescription,
                "Schedule:", cSchedule, "Capacity:", cCapacity, "Instructor:", cInstructor);

        VBox box = new VBox(10, coursesTable, form, new HBox(10, add, update, delete, clear));
        box.setPadding(new Insets(10));
        return new Tab("Courses", box);
    }

    private void loadCourses() {
        ClientConnection.sendInBackground("GET_COURSES;", reply -> {
            coursesTable.getItems().clear();
            for (String line : ClientConnection.getLines(reply)) {
                coursesTable.getItems().add(Course.fromLine(line));
            }
        });
    }

    // the instructor chosen in the ComboBox ("0" = no instructor)
    private String selectedInstructorId() {
        Instructor ins = cInstructor.getValue();
        return ins == null ? "0" : String.valueOf(ins.getInstructorId());
    }

    private void clearCourseForm() {
        coursesTable.getSelectionModel().clearSelection();
        cName.clear();
        cDescription.clear();
        cDepartment.clear();
        cSchedule.clear();
        cCapacity.clear();
        cInstructor.setValue(null);
    }

    // ===================================================================
    //  Reports
    // ===================================================================
    private Tab reportsTab() {
        reportArea.setEditable(false);
        reportArea.setStyle("-fx-font-family: Consolas; -fx-font-size: 13px;");

        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> loadReport());

        Button export = new Button("Export to CSV");
        export.setOnAction(e -> exportCsv());

        VBox box = new VBox(10, new HBox(10, refresh, export), reportArea);
        box.setPadding(new Insets(10));

        Tab tab = new Tab("Reports", box);
        tab.setOnSelectionChanged(e -> {
            if (tab.isSelected()) loadReport();
        });
        return tab;
    }

    private void loadReport() {
        ClientConnection.sendInBackground("REPORT", reply -> {
            reportLines = ClientConnection.getLines(reply);   // kept for the CSV export
            StringBuilder text = new StringBuilder("REGISTRATION SUMMARY\n\n");
            text.append(String.format("%-28s %-20s %-14s %s%n", "Course", "Instructor", "Registered", "Average"));
            for (String line : reportLines) {
                String[] p = line.split(";", -1);   // name;instructor;enrolled;capacity;average
                text.append(String.format("%-28s %-20s %-14s %s%n", p[0], p[1], p[2] + " / " + p[3], p[4]));
            }

            // second request: who is online now
            ClientConnection.sendInBackground("ONLINE_USERS", reply2 -> {
                text.append("\n\nONLINE USERS NOW\n\n");
                for (String name : ClientConnection.getLines(reply2)) {
                    text.append("- ").append(name).append("\n");
                }
                reportArea.setText(text.toString());
            });
        });
    }

    // BONUS: save the registration summary as a .csv file (opens in Excel)
    private void exportCsv() {
        if (reportLines.isEmpty()) {
            UIHelper.showError("The report is empty. Press Refresh first.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("registration_report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = chooser.showSaveDialog(stage);
        if (file == null) return;   // the user pressed Cancel

        try (PrintWriter writer = new PrintWriter(file, "UTF-8")) {
            writer.println("Course,Instructor,Registered,Capacity,Average Grade");
            for (String line : reportLines) {
                String[] p = line.split(";", -1);
                writer.println(p[0].replace(",", " ") + "," + p[1].replace(",", " ") + ","
                        + p[2] + "," + p[3] + "," + p[4]);
            }
            UIHelper.showMessage(Alert.AlertType.INFORMATION, "Report saved to:\n" + file.getAbsolutePath());
        } catch (IOException ex) {
            UIHelper.showError("Could not save the file: " + ex.getMessage());
        }
    }

    // after add / update / delete: show the result and reload the table
    private void afterSave(String reply, String what) {
        UIHelper.showReply(reply);
        if (!ClientConnection.isOk(reply)) return;

        if (what.equals("students")) {
            loadStudents();
            clearStudentForm();
        } else if (what.equals("instructors")) {
            loadInstructors();
            loadCourses();   // instructor names appear in the courses table
            clearInstructorForm();
        } else {
            loadCourses();
            clearCourseForm();
        }
    }
}
