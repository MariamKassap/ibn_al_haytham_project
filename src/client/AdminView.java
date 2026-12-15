package client;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

import common.Protocol;
import common.Request;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/** Admin dashboard: manage students, instructors, courses; reports. */
public class AdminView {

    public TabPane getTabs() {
        return new TabPane(
                new UsersPanel("STUDENT").tab("Students"),
                new UsersPanel("INSTRUCTOR").tab("Instructors"),
                new CoursesPanel().tab(),
                new ReportsPanel().tab(),
                new ProfileTab().build());
    }

    // =====================================================================
    //  Students / Instructors (same panel, different role)
    // =====================================================================
    private static class UsersPanel {
        private final String role;
        private final boolean student;
        // [user_id, username, full_name, email, department, academic_year, student_id/instructor_id]
        private final TableView<String[]> table;
        private final TextField filter = new TextField();
        private List<String[]> allRows = new ArrayList<>();

        UsersPanel(String role) {
            this.role = role;
            this.student = role.equals("STUDENT");
            table = UI.table("", "Username", "Full name", "E-mail", "Department",
                    student ? "Year" : "", student ? "Student ID" : "Instructor ID");
        }

        Tab tab(String title) {
            filter.setPromptText("Filter by name, username or department...");
            filter.textProperty().addListener((o, a, b) -> applyFilter());
            HBox.setHgrow(filter, Priority.ALWAYS);

            Button add = new Button("Add");
            add.setOnAction(e -> openForm(null));
            Button edit = new Button("Edit");
            edit.setOnAction(e -> {
                String[] row = UI.selected(table, "a user");
                if (row != null) openForm(row);
            });
            Button delete = new Button("Delete");
            delete.setStyle("-fx-base: #c62828;");
            delete.setOnAction(e -> delete());

            VBox box = new VBox(10, new HBox(10, filter, add, edit, delete), table);
            VBox.setVgrow(table, Priority.ALWAYS);
            box.setStyle("-fx-padding: 10;");

            Tab tab = new Tab(title, box);
            tab.setOnSelectionChanged(e -> { if (tab.isSelected()) load(); });
            if (student) load();   // first tab: load immediately
            return tab;
        }

        private void load() {
            Async.call(new Request(Protocol.LIST_USERS, role), r -> {
                allRows = r.getRows();
                applyFilter();
            });
        }

        /** Client-side filtering of rows already downloaded. */
        private void applyFilter() {
            String f = filter.getText().toLowerCase().trim();
            List<String[]> shown = new ArrayList<>();
            for (String[] row : allRows) {
                if (f.isEmpty() || (row[1] + " " + row[2] + " " + row[4]).toLowerCase().contains(f)) shown.add(row);
            }
            UI.fill(table, shown);
        }

        /** row == null -> Add, otherwise Edit that user. */
        private void openForm(String[] row) {
            boolean adding = row == null;
            TextField username = new TextField(adding ? "" : row[1]);
            username.setDisable(!adding);              // username can't be changed
            PasswordField password = new PasswordField();
            password.setPromptText(adding ? "at least 4 characters" : "leave empty to keep the same");
            TextField fullName = new TextField(adding ? "" : row[2]);
            TextField email = new TextField(adding ? "" : row[3]);
            TextField department = new TextField(adding ? "" : row[4]);
            ComboBox<String> year = new ComboBox<>();
            year.getItems().addAll("1", "2", "3", "4", "5");
            year.setValue(adding ? "1" : row[5]);

            Dialog<ButtonType> d = new Dialog<>();
            d.setTitle((adding ? "Add " : "Edit ") + role.toLowerCase());
            d.getDialogPane().setContent(student
                    ? UI.form("Username:", username, "Password:", password, "Full name:", fullName,
                              "E-mail:", email, "Department:", department, "Academic year:", year)
                    : UI.form("Username:", username, "Password:", password, "Full name:", fullName,
                              "E-mail:", email, "Department:", department));
            d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            // validate before the dialog closes
            d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
                String problem = null;
                if (adding && username.getText().isBlank()) problem = "Username is required.";
                else if (adding && password.getText().length() < 4) problem = "Password must be at least 4 characters.";
                else if (!adding && !password.getText().isEmpty() && password.getText().length() < 4)
                    problem = "Password must be at least 4 characters.";
                else if (fullName.getText().isBlank()) problem = "Full name is required.";
                else if (department.getText().isBlank()) problem = "Department is required.";
                if (problem != null) { UI.error(problem); ev.consume(); }
            });

            if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            Request req = adding
                    ? new Request(Protocol.ADD_USER, username.getText().trim(), password.getText(),
                        fullName.getText().trim(), email.getText().trim(), role, department.getText().trim(),
                        student ? year.getValue() : "")
                    : new Request(Protocol.UPDATE_USER, row[0], fullName.getText().trim(), email.getText().trim(),
                        department.getText().trim(), student ? year.getValue() : "", password.getText());
            Async.call(req, r -> { UI.info(r.getMessage()); load(); });
        }

        private void delete() {
            String[] row = UI.selected(table, "a user");
            if (row == null) return;
            String extra = student ? "\nTheir registrations and grades will be deleted too."
                                   : "\nTheir courses will become unassigned.";
            if (!UI.confirm("Delete " + row[2] + " (" + row[1] + ")?" + extra)) return;
            Async.call(new Request(Protocol.DELETE_USER, row[0]), r -> { UI.info(r.getMessage()); load(); });
        }
    }

    // =====================================================================
    //  Courses
    // =====================================================================
    private static class CoursesPanel {
        // [course_id, course_name, department, instructor, schedule, capacity, enrolled, seats_left]
        private final TableView<String[]> table =
                UI.table("ID", "Course", "Department", "Instructor", "Schedule", "Capacity", "Enrolled", "Seats left");
        private final TextField search = new TextField();

        Tab tab() {
            search.setPromptText("Search courses...");
            search.textProperty().addListener((o, a, b) -> load());
            HBox.setHgrow(search, Priority.ALWAYS);

            Button add = new Button("Add");
            add.setOnAction(e -> withInstructors(list -> openForm(null, list)));
            Button edit = new Button("Edit");
            edit.setOnAction(e -> {
                String[] row = UI.selected(table, "a course");
                if (row != null) Async.call(new Request(Protocol.COURSE_DETAILS, row[0]),
                        r -> withInstructors(list -> openForm(r.firstRow(), list)));
            });
            Button assign = new Button("Assign instructor");
            assign.setOnAction(e -> assign());
            Button students = new Button("View students");
            students.setOnAction(e -> showStudents());
            Button delete = new Button("Delete");
            delete.setStyle("-fx-base: #c62828;");
            delete.setOnAction(e -> {
                String[] row = UI.selected(table, "a course");
                if (row == null || !UI.confirm("Delete \"" + row[1] + "\"?\nAll its registrations and grades will be deleted.")) return;
                Async.call(new Request(Protocol.DELETE_COURSE, row[0]), r -> { UI.info(r.getMessage()); load(); });
            });

            VBox box = new VBox(10, new HBox(10, search, add, edit, assign, students, delete), table);
            VBox.setVgrow(table, Priority.ALWAYS);
            box.setStyle("-fx-padding: 10;");
            Tab tab = new Tab("Courses", box);
            tab.setOnSelectionChanged(e -> { if (tab.isSelected()) load(); });
            return tab;
        }

        private void load() {
            Async.call(new Request(Protocol.GET_COURSES, search.getText()), r -> UI.fill(table, r.getRows()));
        }

        /** Loads the instructor list, then continues (the combo box needs it). Items look like "3 - Dr. Sara". */
        private void withInstructors(java.util.function.Consumer<List<String>> next) {
            Async.call(new Request(Protocol.LIST_INSTRUCTORS), r -> {
                List<String> items = new ArrayList<>();
                items.add("(none)");
                for (String[] i : r.getRows()) items.add(i[0] + " - " + i[1]);
                next.accept(items);
            });
        }

        private static String idOf(String comboItem) {
            return comboItem == null || comboItem.startsWith("(") ? "" : comboItem.split(" - ")[0];
        }

        /** c == null -> Add; else c = COURSE_DETAILS row. */
        private void openForm(String[] c, List<String> instructors) {
            boolean adding = c == null;
            TextField name = new TextField(adding ? "" : c[1]);
            TextArea description = new TextArea(adding ? "" : c[2]);
            description.setPrefRowCount(3);
            description.setWrapText(true);
            TextField department = new TextField(adding ? "" : c[3]);
            TextField schedule = new TextField(adding ? "" : c[5]);
            schedule.setPromptText("e.g. Sun/Tue 10:00-11:30");
            TextField capacity = new TextField(adding ? "30" : c[6]);
            ComboBox<String> instructor = new ComboBox<>();
            instructor.getItems().addAll(instructors);
            instructor.setValue("(none)");
            if (!adding) {
                for (String item : instructors) if (idOf(item).equals(c[9])) instructor.setValue(item);
            }

            Dialog<ButtonType> d = new Dialog<>();
            d.setTitle(adding ? "Add course" : "Edit course");
            d.getDialogPane().setContent(UI.form("Name:", name, "Description:", description,
                    "Department:", department, "Schedule:", schedule, "Capacity:", capacity, "Instructor:", instructor));
            d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
                String problem = null;
                if (name.getText().isBlank()) problem = "Course name is required.";
                else if (department.getText().isBlank()) problem = "Department is required.";
                else {
                    try {
                        if (Integer.parseInt(capacity.getText().trim()) <= 0) problem = "Capacity must be more than 0.";
                    } catch (NumberFormatException ex) {
                        problem = "Capacity must be a whole number.";
                    }
                }
                if (problem != null) { UI.error(problem); ev.consume(); }
            });

            if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            String[] fields = { name.getText().trim(), description.getText().trim(), department.getText().trim(),
                    schedule.getText().trim(), capacity.getText().trim(), idOf(instructor.getValue()) };
            Request req;
            if (adding) {
                req = new Request(Protocol.ADD_COURSE, fields);
            } else {
                String[] withId = new String[7];
                withId[0] = c[0];
                System.arraycopy(fields, 0, withId, 1, 6);
                req = new Request(Protocol.UPDATE_COURSE, withId);
            }
            Async.call(req, r -> { UI.info(r.getMessage()); load(); });
        }

        private void assign() {
            String[] row = UI.selected(table, "a course");
            if (row == null) return;
            withInstructors(list -> {
                var dialog = new javafx.scene.control.ChoiceDialog<>(list.get(0), list);
                dialog.setTitle("Assign instructor");
                dialog.setHeaderText("Instructor for \"" + row[1] + "\"");
                dialog.showAndWait().ifPresent(choice ->
                        Async.call(new Request(Protocol.ASSIGN_INSTRUCTOR, row[0], idOf(choice)),
                                r -> { UI.info(r.getMessage()); load(); }));
            });
        }

        private void showStudents() {
            String[] row = UI.selected(table, "a course");
            if (row == null) return;
            Async.call(new Request(Protocol.CLASS_LIST, row[0]), r -> {
                TableView<String[]> t = UI.table("", "Student ID", "Name", "Department", "Year", "Grade", "Remarks");
                UI.fill(t, r.getRows());
                t.setPrefSize(650, 350);
                Dialog<ButtonType> d = new Dialog<>();
                d.setTitle("Students in " + row[1] + " (" + r.getRows().size() + "/" + row[5] + ")");
                d.getDialogPane().setContent(t);
                d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                d.showAndWait();
            });
        }
    }

    // =====================================================================
    //  Reports (+ bonus: connected users, audit log, CSV export)
    // =====================================================================
    private static class ReportsPanel {
        // [course_id, course_name, instructor, capacity, enrolled, seats_left, graded, average_grade]
        private final TableView<String[]> summary =
                UI.table("ID", "Course", "Instructor", "Capacity", "Enrolled", "Seats left", "Graded", "Average");
        private final TableView<String[]> online = UI.table("Name", "Role", "Address");
        private final TableView<String[]> audit = UI.table("Time", "Admin", "Action");

        Tab tab() {
            Button refresh = new Button("Refresh");
            refresh.setOnAction(e -> load());
            Button export = new Button("Export summary to CSV");
            export.setOnAction(e -> exportCsv());

            HBox lower = new HBox(10,
                    new VBox(5, ProfileTab.title("Connected users"), online),
                    new VBox(5, ProfileTab.title("Audit log"), audit));
            HBox.setHgrow(lower.getChildren().get(1), Priority.ALWAYS);

            VBox box = new VBox(10, new HBox(10, refresh, export),
                    ProfileTab.title("Registration summary"), summary, lower);
            VBox.setVgrow(summary, Priority.ALWAYS);
            box.setStyle("-fx-padding: 10;");
            Tab tab = new Tab("Reports", box);
            tab.setOnSelectionChanged(e -> { if (tab.isSelected()) load(); });
            return tab;
        }

        private void load() {
            Async.call(new Request(Protocol.REPORT_SUMMARY), r -> UI.fill(summary, r.getRows()));
            Async.call(new Request(Protocol.CONNECTED_USERS), r -> UI.fill(online, r.getRows()));
            Async.call(new Request(Protocol.AUDIT_LOG), r -> UI.fill(audit, r.getRows()));
        }

        private void exportCsv() {
            FileChooser fc = new FileChooser();
            fc.setInitialFileName("registration_summary.csv");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
            File file = fc.showSaveDialog(summary.getScene().getWindow());
            if (file == null) return;
            try (PrintWriter pw = new PrintWriter(file, "UTF-8")) {
                List<String> headers = new ArrayList<>();
                for (TableColumn<String[], ?> col : summary.getColumns()) headers.add(col.getText());
                pw.println(String.join(",", headers));
                for (String[] row : summary.getItems()) {
                    List<String> cells = new ArrayList<>();
                    for (String v : row) cells.add("\"" + v.replace("\"", "\"\"") + "\"");
                    pw.println(String.join(",", cells));
                }
                UI.info("Saved to " + file.getAbsolutePath());
            } catch (IOException ex) {
                UI.error("Could not save: " + ex.getMessage());
            }
        }
    }
}
