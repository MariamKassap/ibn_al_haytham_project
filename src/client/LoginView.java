package client;

import common.Protocol;
import common.Request;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Login screen with input validation. */
public class LoginView {
    private final TextField serverField = new TextField("localhost:" + Protocol.DEFAULT_PORT);
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Label errorLabel = new Label();
    private final Button loginButton = new Button("Login");

    public Parent getRoot() {
        Label title = new Label("Smart University");
        title.setStyle("-fx-font-size: 26; -fx-font-weight: bold; -fx-text-fill: #1f4e79;");
        Label subtitle = new Label("Sign in to continue");

        usernameField.setPromptText("username");
        passwordField.setPromptText("password");
        errorLabel.setStyle("-fx-text-fill: red;");
        loginButton.setDefaultButton(true);           // Enter key presses it
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setOnAction(e -> login());

        GridPane form = UI.form("Server:", serverField, "Username:", usernameField, "Password:", passwordField);

        VBox box = new VBox(12, title, subtitle, form, loginButton, errorLabel,
                new Label("Sample accounts: admin / dr.sara / ahmed  — password 1234"));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(30));
        box.setMaxWidth(380);
        box.setStyle("-fx-background-color: white; -fx-background-radius: 10; "
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 12, 0, 0, 3);");

        StackPane root = new StackPane(box);
        root.setStyle("-fx-background-color: #e8eef5;");
        return root;
    }

    private void login() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        // client-side validation (the server validates again)
        if (username.isEmpty() || password.isEmpty()) {
            errorLabel.setText("Please enter username and password.");
            return;
        }
        if (serverField.getText().isBlank()) serverField.setText("localhost:" + Protocol.DEFAULT_PORT);
        String[] hostPort = serverField.getText().trim().split(":");
        try {
            ServerConnection.get().setServer(hostPort[0],
                    hostPort.length > 1 ? Integer.parseInt(hostPort[1]) : Protocol.DEFAULT_PORT);
        } catch (NumberFormatException ex) {
            errorLabel.setText("Server must look like host:port, e.g. localhost:5050");
            return;
        }

        errorLabel.setText("");
        loginButton.setDisable(true);   // avoid double clicks while waiting
        Async.call(new Request(Protocol.LOGIN, username, password),
                response -> {
                    String[] row = response.firstRow();    // [user_id, role, full_name, role_id]
                    Session.userId = Integer.parseInt(row[0]);
                    Session.role = row[1];
                    Session.fullName = row[2];
                    Session.roleId = Integer.parseInt(row[3]);
                    ClientMain.showDashboard();
                },
                error -> {
                    loginButton.setDisable(false);
                    errorLabel.setText(error);
                    passwordField.clear();
                });
    }
}
