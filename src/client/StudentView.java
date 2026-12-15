package client;

import common.Protocol;
import common.Request;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Student dashboard: browse/register, my courses/drop, grades, profile. */
public class StudentView {
    // [course_id, course_name, department, instructor, schedule, capacity, enrolled, seats_left]
    private final TableView<String[]> coursesTable =
            UI.table("", "Course", "Department", "Instructor", "Schedule", "Capacity", "Enrolled", "Seats left");
    // [course_id, course_name, instructor, schedule, enrollment_date]
    private final TableView<String[]> myCoursesTable =
            UI.table("", "Course", "Instructor", "Schedule", "Registered on");
    // [course_name, grade, letter, remarks]
    private final TableView<String[]> gradesTable = UI.table("Course", "Grade", "Letter", "Remarks");
    private final Label averageLabel = new Label();
    private final TextField searchField = new TextField();

    public TabPane getTabs() {
        TabPane tabs = new TabPane(browseTab(), myCoursesTab(), gradesTab(), new ProfileTab().build());
        loadCourses();
        return tabs;
    }

    // ---------------- Browse courses ----------------
    private Tab browseTab() {
        searchField.setPromptText("Search by course, department or instructor...");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        // live search: every key typed asks the server again (still on a background thread)
        searchField.textProperty().addListener((obs, oldV, newV) -> loadCourses());

        Button details = new Button("Details");
        details.setOnAction(e -> {
            String[] row = UI.selected(coursesTable, "a course");
            if (row != null) CourseDetailsDialog.show(row[0], this::refreshAll);
        });
        Button register = new Button("Register");
        register.setStyle("-fx-base: #2e7d32;");
        register.setOnAction(e -> {
            String[] row = UI.selected(coursesTable, "a course");
            if (row != null) CourseDetailsDialog.register(row[0], row[1], this::refreshAll);
        });
        coursesTable.setRowFactory(tv -> {      // double-click a row = details
            var tableRow = new javafx.scene.control.TableRow<String[]>();
            tableRow.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !tableRow.isEmpty()) CourseDetailsDialog.show(tableRow.getItem()[0], this::refreshAll);
            });
            return tableRow;
        });

        BorderPane pane = new BorderPane(coursesTable);
        pane.setTop(new HBox(10, searchField));
        pane.setBottom(new HBox(10, details, register));
        pane.setStyle("-fx-padding: 10;");
        BorderPane.setMargin(coursesTable, new javafx.geometry.Insets(10, 0, 10, 0));
        return new Tab("Browse Courses", pane);
    }

    private void loadCourses() {
        Async.call(new Request(Protocol.GET_COURSES, searchField.getText()), r -> UI.fill(coursesTable, r.getRows()));
    }

    // ---------------- My courses ----------------
    private Tab myCoursesTab() {
        Button drop = new Button("Drop selected course");
        drop.setStyle("-fx-base: #c62828;");
        drop.setOnAction(e -> {
            String[] row = UI.selected(myCoursesTable, "a course");
            if (row == null || !UI.confirm("Drop \"" + row[1] + "\"?")) return;
            Async.call(new Request(Protocol.DROP_COURSE, row[0]), r -> {
                UI.info(r.getMessage());
                refreshAll();
            });
        });
        VBox box = new VBox(10, myCoursesTable, drop);
        VBox.setVgrow(myCoursesTable, Priority.ALWAYS);
        box.setStyle("-fx-padding: 10;");
        Tab tab = new Tab("My Courses", box);
        tab.setOnSelectionChanged(e -> { if (tab.isSelected()) loadMyCourses(); });
        return tab;
    }

    private void loadMyCourses() {
        Async.call(new Request(Protocol.MY_COURSES), r -> UI.fill(myCoursesTable, r.getRows()));
    }

    // ---------------- Grades ----------------
    private Tab gradesTab() {
        averageLabel.setStyle("-fx-font-size: 14; -fx-font-weight: bold;");
        VBox box = new VBox(10, gradesTable, averageLabel);
        VBox.setVgrow(gradesTable, Priority.ALWAYS);
        box.setStyle("-fx-padding: 10;");
        Tab tab = new Tab("Grades & Results", box);
        tab.setOnSelectionChanged(e -> { if (tab.isSelected()) loadGrades(); });
        return tab;
    }

    private void loadGrades() {
        Async.call(new Request(Protocol.VIEW_GRADES), r -> {
            UI.fill(gradesTable, r.getRows());
            double sum = 0;
            int count = 0;
            for (String[] row : r.getRows()) {
                if (!row[1].isEmpty()) { sum += Double.parseDouble(row[1]); count++; }
            }
            averageLabel.setText(count == 0 ? "No grades published yet."
                    : String.format("Average: %.2f  (%s)  — %d of %d courses graded",
                        sum / count, UI.letter(String.valueOf(sum / count)), count, r.getRows().size()));
        });
    }

    private void refreshAll() {
        loadCourses();
        loadMyCourses();
    }
}
