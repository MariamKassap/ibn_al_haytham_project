package client;

import common.Protocol;
import common.Request;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;

/** Shows instructor, schedule and available seats of one course. Students also get a Register button. */
public final class CourseDetailsDialog {
    private CourseDetailsDialog() {}

    /** onRegistered runs after a successful registration (to refresh the lists). */
    public static void show(String courseId, Runnable onRegistered) {
        Async.call(new Request(Protocol.COURSE_DETAILS, courseId), r -> {
            // [course_id, course_name, description, department, instructor, schedule, capacity, enrolled, seats_left, instructor_id]
            String[] c = r.firstRow();
            Label desc = new Label(c[2]);
            desc.setWrapText(true);
            desc.setMaxWidth(350);
            Label seats = new Label(c[8] + " of " + c[6]);
            if (Integer.parseInt(c[8]) <= 0) seats.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");

            GridPane grid = UI.form(
                    "Course:", new Label(c[1]),
                    "Department:", new Label(c[3]),
                    "Instructor:", new Label(c[4]),
                    "Schedule:", new Label(c[5]),
                    "Available seats:", seats,
                    "Description:", desc);

            Dialog<ButtonType> d = new Dialog<>();
            d.setTitle("Course details");
            d.getDialogPane().setContent(grid);
            ButtonType register = new ButtonType("Register", ButtonBar.ButtonData.OK_DONE);
            if (Session.role.equals("STUDENT")) d.getDialogPane().getButtonTypes().add(register);
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

            d.showAndWait().ifPresent(choice -> {
                if (choice == register) register(c[0], c[1], onRegistered);
            });
        });
    }

    /** Registration with confirmation + success / error message. */
    public static void register(String courseId, String courseName, Runnable onRegistered) {
        if (!UI.confirm("Register in \"" + courseName + "\"?")) return;
        Async.call(new Request(Protocol.REGISTER_COURSE, courseId), r -> {
            UI.info(r.getMessage());
            if (onRegistered != null) onRegistered.run();
        });
    }
}
