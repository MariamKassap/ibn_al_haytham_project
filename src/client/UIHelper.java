package client;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

// Small things every screen needs
public class UIHelper {

    // adds a column to a table. "property" is the getter name in the model:
    // "courseName" -> getCourseName()
    public static <T> void addColumn(TableView<T> table, String title, String property) {
        TableColumn<T, Object> column = new TableColumn<>(title);
        column.setCellValueFactory(new PropertyValueFactory<>(property));
        table.getColumns().add(column);
    }

    // shows the server's reply: green info if OK, red error if not
    public static void showReply(String reply) {
        if (ClientConnection.isOk(reply)) {
            showMessage(Alert.AlertType.INFORMATION, ClientConnection.getMessage(reply));
        } else {
            showMessage(Alert.AlertType.ERROR, ClientConnection.getMessage(reply));
        }
    }

    public static void showError(String text) {
        showMessage(Alert.AlertType.ERROR, text);
    }

    public static void showMessage(Alert.AlertType type, String text) {
        Alert alert = new Alert(type, text);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    public static boolean confirm(String question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.NO);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    // blue bar at the top of every dashboard: "Welcome, name"  .......  [Logout]
    public static HBox topBar(Stage stage, String fullName, String role) {
        Label welcome = new Label("Welcome, " + fullName + "  (" + role + ")");
        welcome.setStyle("-fx-text-fill: white; -fx-font-size: 15px; -fx-font-weight: bold;");

        Button logout = new Button("Logout");
        logout.setOnAction(e -> {
            if (confirm("Do you want to log out?")) {
                ClientConnection.sendInBackground("LOGOUT", reply -> LoginController.showLogin(stage));
            }
        });

        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);

        HBox bar = new HBox(10, welcome, space, logout);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(10));
        bar.setStyle("-fx-background-color: #1f4e79;");
        return bar;
    }
}
