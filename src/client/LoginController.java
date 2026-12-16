package client;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import model.User;

// The client app starts here (main) and shows the login screen
public class LoginController extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        stage.setOnCloseRequest(e -> ClientConnection.close());
        showLogin(stage);
        stage.show();
    }

    public static void showLogin(Stage stage) {
        Label title = new Label("inb elhaithem project .. ");
        title.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #1f4e79;");

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");

        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: red;");

        Button loginButton = new Button("Login");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setDefaultButton(true); // pressing Enter clicks it

        loginButton.setOnAction(e -> {
            String username = usernameField.getText().trim();
            String password = passwordField.getText();

            // input validation
            if (username.isEmpty() || password.isEmpty()) {
                errorLabel.setText("Please enter username and password");
                return;
            }

            loginButton.setDisable(true);
            String request = ClientConnection.makeRequest("LOGIN", username, password);

            ClientConnection.sendInBackground(request, reply -> {
                loginButton.setDisable(false);
                if (!ClientConnection.isOk(reply)) {
                    errorLabel.setText(ClientConnection.getMessage(reply));
                    passwordField.clear();
                    return;
                }
                // role-based access: open the dashboard of this user's role
                User user = User.fromLine(ClientConnection.getLines(reply).get(0));
                switch (user.getRole()) {
                    case "STUDENT":
                        new StudentController(stage, user).show();
                        break;
                    case "INSTRUCTOR":
                        new InstructorController(stage, user).show();
                        break;
                    case "ADMIN":
                        new AdminController(stage, user).show();
                        break;
                }
            });
        });

        VBox box = new VBox(12, title, usernameField, passwordField, loginButton, errorLabel,
                new Label("Test accounts: admin / dr.sara / ahmed   (password: 1234)"));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(40));
        box.setMaxWidth(380);

        VBox root = new VBox(box);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: #e8eef5;");

        stage.setTitle("Smart University - Login");
        stage.setScene(new Scene(root, 950, 600));
    }
}
